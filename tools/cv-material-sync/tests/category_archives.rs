use serde_json::{Value, json};
use std::{fs, io::Read, process::Command};

#[test]
fn sync_keeps_category_archives_stable_and_refreshes_only_changed_assets() {
    let temp = tempfile::tempdir().unwrap();
    let root = temp.path();
    let graphics = root.join("graphics");
    fs::create_dir(&graphics).unwrap();
    let config = root.join("config.json");
    fs::write(
        &config,
        json!({"db_server":"unused", "db_name":"unused", "root_dir":root}).to_string(),
    )
    .unwrap();
    let catalog = root.join("catalog.json");
    fs::write(&catalog, json!({
        "materials":[
            {"id":1,"name":"Sheet","layers":[{"typeId":1,"textureId":10}]},
            {"id":2,"name":"Counter","layers":[{"typeId":1,"textureId":20}]}, {"id":3,"name":"Hardware with no layers"}
        ],
        "folders":[{"id":1,"name":"Panel Stock"},{"id":2,"name":"Melamine","parentId":1},{"id":3,"name":"Counter Top"}],
        "folderItems":[{"materialId":1,"folderId":2},{"materialId":2,"folderId":3}],
        "textures":[{"id":10,"name":"Oak","sourcePath":"oak.png"},{"id":20,"name":"Stone","sourcePath":"stone.png"}]
    }).to_string()).unwrap();
    let write_image = |name, red| {
        image::RgbImage::from_pixel(3, 2, image::Rgb([red, 32, 64]))
            .save(graphics.join(name))
            .unwrap();
    };
    write_image("oak.png", 11);
    write_image("stone.png", 22);
    let library = root.join(".metadata/material_texture_library");
    let sync = || {
        let output = Command::new(env!("CARGO_BIN_EXE_cv-material-sync"))
            .args([&config, &graphics, &root.join("cache"), &catalog])
            .output()
            .unwrap();
        assert!(
            output.status.success(),
            "{}",
            String::from_utf8_lossy(&output.stderr)
        );
        fs::read(library.join("manifest.json")).unwrap()
    };
    let initial = sync();
    let before: Value = serde_json::from_slice(&initial).unwrap();
    assert_eq!(
        before["materials"][0]["folderPath"],
        json!(["Panel Stock", "Melamine"])
    );
    let panel = before["materials"][0]["archive"].as_str().unwrap();
    let counter = before["materials"][1]["archive"].as_str().unwrap();
    assert_ne!(panel, counter);
    let mut zip = zip::ZipArchive::new(fs::File::open(library.join(panel)).unwrap()).unwrap();
    assert_eq!(zip.len(), 1);
    let mut jxl = Vec::new();
    zip.by_name(before["textures"][0]["file"].as_str().unwrap())
        .unwrap()
        .read_to_end(&mut jxl)
        .unwrap();
    assert!(jxl.starts_with(&[0xff, 0x0a]));
    assert_eq!(initial, sync());
    write_image("oak.png", 55);
    let changed: Value = serde_json::from_slice(&sync()).unwrap();
    assert_ne!(changed["materials"][0]["archive"], panel);
    assert_eq!(changed["materials"][1]["archive"], counter);
    assert!(library.join(panel).is_file());
    fs::remove_file(graphics.join("oak.png")).unwrap();
    let missing: Value = serde_json::from_slice(&sync()).unwrap();
    assert_eq!(missing, changed);
}
