mod assets;
pub mod mappings;

use anyhow::{Context, Result, ensure};
use serde_json::{Value, json};
use sha2::{Digest, Sha256};
use std::{
    collections::{BTreeMap, BTreeSet},
    fs::{self, File, OpenOptions},
    io,
    os::windows::fs::OpenOptionsExt,
    path::{Path, PathBuf},
};
use zip::{ZipArchive, ZipWriter, write::SimpleFileOptions};

const LIBRARY_PATH: &str = ".metadata/material_texture_library";

pub fn publish(ready_jobs: &Path, graphics: &Path, cache: &Path, mut catalog: Value) -> Result<()> {
    ensure!(ready_jobs.is_dir(), "Ready Jobs is unavailable");
    let graphics = graphics
        .canonicalize()
        .context("CV Graphics is unavailable")?;
    ensure!(graphics.is_dir(), "CV Graphics is unavailable");
    let mut materials = take_rows(&mut catalog, "materials")?;
    let mut textures = take_rows(&mut catalog, "textures")?;
    let folders = take_rows(&mut catalog, "folders")?;
    let folder_items = take_rows(&mut catalog, "folderItems")?;
    ensure!(
        !materials.is_empty(),
        "CV returned an empty material catalog"
    );

    let root = ready_jobs.join(LIBRARY_PATH);
    let archives = root.join("archives");
    fs::create_dir_all(&archives)?;
    fs::create_dir_all(cache)?;
    let _lock = OpenOptions::new()
        .write(true)
        .create(true)
        .truncate(false)
        .share_mode(0)
        .open(root.join(".publish.lock"))
        .context("Material sync is already running")?;
    let manifest_path = root.join("manifest.json");
    let previous = match fs::read(&manifest_path) {
        Ok(bytes) => {
            let manifest: Value =
                serde_json::from_slice(&bytes).context("Invalid existing manifest")?;
            ensure!(
                manifest["schemaVersion"] == 2,
                "Unsupported existing manifest"
            );
            manifest
        }
        Err(error) if error.kind() == io::ErrorKind::NotFound => Value::Null,
        Err(error) => return Err(error.into()),
    };
    let old_textures: BTreeMap<_, _> = previous["textures"]
        .as_array()
        .into_iter()
        .flatten()
        .filter_map(|texture| Some((texture["id"].as_i64()?, texture)))
        .collect();
    let mut image_files = BTreeMap::new();
    let mut image_count = 0;
    for texture in &mut textures {
        let id = required_id(texture)?;
        if let Some(path) =
            assets::prepare(texture, old_textures.get(&id).copied(), &graphics, cache)?
        {
            image_count += 1;
            image_files.insert(id, (texture["file"].as_str().unwrap().to_owned(), path));
        }
    }
    let folder_index: BTreeMap<_, _> = folders
        .iter()
        .filter_map(|folder| Some((folder["id"].as_i64()?, folder)))
        .collect();
    let mut assignments = BTreeMap::new();
    for item in folder_items {
        if let Some((material, category)) = item["materialId"].as_i64().zip(
            item["folderId"]
                .as_i64()
                .and_then(|id| folder_path(id, &folder_index)),
        ) {
            assignments.entry(material).or_insert(category);
        }
    }
    let mut categories = BTreeMap::<i64, Category>::new();
    let mut material_categories = Vec::with_capacity(materials.len());
    for material in &mut materials {
        let id = required_id(material)?;
        if material["layers"].is_null() {
            material["layers"] = json!([]);
        }
        let (category_id, path) = assignments
            .remove(&id)
            .unwrap_or_else(|| (0, vec!["Unfiled".to_owned()]));
        let category = categories.entry(category_id).or_insert_with(|| Category {
            name: path[0].clone(),
            files: BTreeMap::new(),
        });
        for layer in material["layers"]
            .as_array()
            .context("Invalid material layers")?
        {
            if let Some((name, source)) = layer["textureId"]
                .as_i64()
                .and_then(|id| image_files.get(&id))
            {
                category.files.insert(name.clone(), source.clone());
            }
        }
        material["folderPath"] = json!(path);
        material_categories.push(category_id);
    }
    let mut archive_paths = BTreeMap::new();
    for (id, category) in categories {
        if !category.files.is_empty() {
            archive_paths.insert(id, publish_archive(&archives, id, category)?);
        }
    }
    for (material, category) in materials.iter_mut().zip(material_categories) {
        if let Some(archive) = archive_paths.get(&category) {
            material["archive"] = json!(archive);
        }
    }
    let manifest = json!({
        "schemaVersion": 2, "producer": "CV Material Sync", "physicalUnits": "mm",
        "materials": materials, "textures": textures,
    });
    if manifest != previous {
        let mut temporary = staged_file(&root)?;
        serde_json::to_writer_pretty(&mut temporary, &manifest)?;
        temporary.as_file().sync_all()?;
        temporary.persist(&manifest_path)?;
    }
    println!(
        "{} materials, {image_count} texture entries, {} category ZIPs, manifest {}",
        materials.len(),
        archive_paths.len(),
        if manifest == previous {
            "unchanged"
        } else {
            "updated"
        }
    );
    Ok(())
}

struct Category {
    name: String,
    files: BTreeMap<String, PathBuf>,
}

fn folder_path(mut id: i64, folders: &BTreeMap<i64, &Value>) -> Option<(i64, Vec<String>)> {
    let mut path = Vec::new();
    let mut seen = BTreeSet::new();
    loop {
        let row = folders.get(&id)?;
        let name = row["name"].as_str()?.trim();
        if !seen.insert(id) || name.is_empty() || row["flag"] == 2 {
            return None;
        }
        path.push(name.to_owned());
        match row["parentId"].as_i64().filter(|parent| *parent > 0) {
            Some(parent) => id = parent,
            None => {
                path.reverse();
                return Some((id, path));
            }
        }
    }
}

fn publish_archive(root: &Path, id: i64, category: Category) -> Result<String> {
    let digest = hash(
        category
            .files
            .keys()
            .cloned()
            .collect::<Vec<_>>()
            .join("\n")
            .as_bytes(),
    );
    let slug: String = category
        .name
        .chars()
        .take(36)
        .map(|c| {
            if c.is_ascii_alphanumeric() {
                c.to_ascii_lowercase()
            } else {
                '-'
            }
        })
        .collect();
    let name = format!("{id}-{slug}-{digest}.zip");
    let path = root.join(&name);
    if !archive_verified(&path, &category.files).unwrap_or(false) {
        let mut temporary = staged_file(root)?;
        let mut zip = ZipWriter::new(temporary.as_file_mut());
        for (entry, source) in category.files {
            zip.start_file(entry, SimpleFileOptions::default())?;
            io::copy(&mut File::open(source)?, &mut zip)?;
        }
        zip.finish()?.sync_all()?;
        temporary.persist(&path)?;
    }
    Ok(format!("archives/{name}"))
}

fn archive_verified(path: &Path, files: &BTreeMap<String, PathBuf>) -> Result<bool> {
    let mut zip = ZipArchive::new(File::open(path)?)?;
    if zip.len() != files.len() {
        return Ok(false);
    }
    for name in files.keys() {
        let mut entry = zip.by_name(name)?;
        if entry.size() != fs::metadata(&files[name])?.len() {
            return Ok(false);
        }
        let mut digest = Sha256::new();
        io::copy(&mut entry, &mut digest)?;
        if format!("{:x}.jxl", digest.finalize()) != *name {
            return Ok(false);
        }
    }
    Ok(true)
}

fn take_rows(catalog: &mut Value, key: &str) -> Result<Vec<Value>> {
    match catalog[key].take() {
        Value::Array(rows) => Ok(rows),
        _ => anyhow::bail!("Invalid catalog array {key}"),
    }
}

fn required_id(row: &Value) -> Result<i64> {
    row["id"].as_i64().context("Invalid CV catalog ID")
}

fn staged_file(root: &Path) -> Result<tempfile::NamedTempFile> {
    Ok(tempfile::Builder::new()
        .prefix(".material-")
        .suffix(".tmp")
        .tempfile_in(root)?)
}

fn hash(bytes: &[u8]) -> String {
    format!("{:x}", Sha256::digest(bytes))
}
