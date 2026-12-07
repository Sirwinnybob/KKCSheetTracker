use super::staged_file;
use anyhow::{Context, Result, ensure};
use std::{
    collections::BTreeMap,
    fs,
    io::{self, Write},
    path::Path,
};

pub fn publish(ready_jobs: &Path, source: &Path) -> Result<()> {
    ensure!(ready_jobs.is_dir(), "Ready Jobs is unavailable");
    let bytes = fs::read(source).context("Could not read the local mapping file")?;
    let mappings: BTreeMap<String, String> = serde_json::from_slice(&bytes)
        .context("Local mapping file must be a JSON object of material names")?;

    let metadata = ready_jobs.join(".metadata");
    let destination = metadata.join("material_mappings.json");
    match fs::read(&destination) {
        Ok(existing) if existing == bytes => {
            println!("Material mappings unchanged ({} entries)", mappings.len());
            return Ok(());
        }
        Ok(_) => {}
        Err(error) if error.kind() == io::ErrorKind::NotFound => {}
        Err(error) => return Err(error).context("Could not read the shared mapping file"),
    }

    fs::create_dir_all(&metadata)?;
    let mut staged = staged_file(&metadata)?;
    staged.write_all(&bytes)?;
    staged.as_file().sync_all()?;
    staged.persist(destination)?;
    println!("Material mappings updated ({} entries)", mappings.len());
    Ok(())
}
