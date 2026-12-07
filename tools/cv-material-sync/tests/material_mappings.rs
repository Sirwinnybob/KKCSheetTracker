use serde_json::json;
use std::{fs, process::Command};

#[test]
fn mapping_mirrors_source_bytes_and_keeps_last_good_copy_after_source_failure() {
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
    fs::write(
        &catalog,
        r#"{"materials":[{"id":1,"name":"Oak"}],"textures":[],"folders":[],"folderItems":[]}"#,
    )
    .unwrap();
    let source = root.join("pgm-material-mappings.json");
    let shared = root.join(".metadata/material_mappings.json");
    let sync = || {
        Command::new(env!("CARGO_BIN_EXE_cv-material-sync"))
            .args([&config, &graphics, &root.join("cache"), &catalog])
            .arg("--mappings")
            .arg(&source)
            .output()
            .unwrap()
    };
    let initial = b"{\r\n  \"Oak\": \"Oak CNC\"\r\n}";
    fs::write(&source, initial).unwrap();
    let first = sync();
    assert!(
        first.status.success(),
        "{}",
        String::from_utf8_lossy(&first.stderr)
    );
    assert_eq!(fs::read(&shared).unwrap(), initial);
    let same = sync();
    assert!(same.status.success());
    assert!(String::from_utf8_lossy(&same.stdout).contains("Material mappings unchanged"));

    let changed = br#"{"Walnut":"Walnut CNC"}"#;
    fs::write(&source, changed).unwrap();
    fs::write(&catalog, b"invalid CV response").unwrap();
    assert!(!sync().status.success());
    assert_eq!(fs::read(&shared).unwrap(), changed);

    fs::write(
        &catalog,
        r#"{"materials":[{"id":1,"name":"Oak"}],"textures":[],"folders":[],"folderItems":[]}"#,
    )
    .unwrap();
    fs::write(&source, br#"{"Walnut":17}"#).unwrap();
    assert!(!sync().status.success());
    assert_eq!(fs::read(&shared).unwrap(), changed);
}
