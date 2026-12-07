use super::{hash, staged_file};
use anyhow::{Context, Result, ensure};
use serde_json::{Value, json};
use std::{
    fs,
    io::Write,
    path::{Component, Path, PathBuf},
};

pub fn prepare(
    texture: &mut Value,
    previous: Option<&Value>,
    graphics: &Path,
    cache: &Path,
) -> Result<Option<PathBuf>> {
    let name = texture["name"]
        .as_str()
        .unwrap_or("")
        .trim()
        .to_ascii_lowercase();
    let source = texture["sourcePath"]
        .as_str()
        .unwrap_or("")
        .replace('\\', "/");
    if matches!(name.as_str(), "" | "blank" | "no texture" | "paint grade")
        || source
            .rsplit('/')
            .next()
            .is_some_and(|name| name.eq_ignore_ascii_case("Cabinets.jpg"))
    {
        texture["status"] = json!("solidWhite");
        return Ok(None);
    }
    match encode(texture, &source, graphics, cache, previous) {
        Ok(path) => Ok(Some(path)),
        Err(error) => {
            eprintln!("CV texture {}: {error:#}", texture["id"]);
            if let Some(old) = previous.filter(|old| old["status"] == "ready") {
                let source_hash = old["sourceSha256"]
                    .as_str()
                    .context("Missing previous source hash")?;
                ensure!(is_digest(source_hash), "Invalid previous source hash");
                let cached = cache.join(format!("{source_hash}.jxl"));
                let expected = old["sha256"]
                    .as_str()
                    .context("Missing previous image hash")?;
                ensure!(
                    hash(&fs::read(&cached)?) == expected,
                    "Previous texture cache is damaged"
                );
                *texture = old.clone();
                return Ok(Some(cached));
            }
            texture["status"] = json!("unavailable");
            Ok(None)
        }
    }
}

fn encode(
    texture: &mut Value,
    source: &str,
    graphics: &Path,
    cache: &Path,
    previous: Option<&Value>,
) -> Result<PathBuf> {
    let relative = Path::new(source.trim_start_matches('/'));
    ensure!(
        !source.starts_with("//")
            && !source.contains(':')
            && !relative.as_os_str().is_empty()
            && relative
                .components()
                .all(|part| matches!(part, Component::Normal(_))),
        "Unsafe Graphics path"
    );
    let path = graphics
        .join(relative)
        .canonicalize()
        .context("Source image unavailable")?;
    ensure!(
        path.starts_with(graphics),
        "Texture is outside the Graphics directory"
    );
    let source_bytes = fs::read(&path)?;
    let source_hash = hash(&source_bytes);
    let cached = cache.join(format!("{source_hash}.jxl"));
    if let Some(old) = previous.filter(|old| old["sourceSha256"] == source_hash) {
        if fs::read(&cached)
            .ok()
            .is_some_and(|bytes| old["sha256"] == hash(&bytes))
        {
            for field in [
                "file",
                "sha256",
                "sourceSha256",
                "pixelWidth",
                "pixelHeight",
                "iccNormalizedToSrgb",
                "status",
            ] {
                texture[field] = old[field].clone();
            }
            return Ok(cached);
        }
    }
    let encoded = crate::codec::encode(&source_bytes)?;
    ensure!(
        hash(&fs::read(&path)?) == source_hash,
        "Source changed during encoding"
    );
    let digest = hash(&encoded.bytes);
    let mut temporary = staged_file(cache)?;
    temporary.write_all(&encoded.bytes)?;
    temporary.as_file().sync_all()?;
    temporary.persist(&cached)?;
    texture["file"] = json!(format!("{digest}.jxl"));
    texture["sha256"] = json!(digest);
    texture["sourceSha256"] = json!(source_hash);
    texture["pixelWidth"] = json!(encoded.width);
    texture["pixelHeight"] = json!(encoded.height);
    texture["iccNormalizedToSrgb"] = json!(encoded.icc_normalized);
    texture["status"] = json!("ready");
    Ok(cached)
}

fn is_digest(value: &str) -> bool {
    value.len() == 64 && value.bytes().all(|byte| byte.is_ascii_hexdigit())
}
