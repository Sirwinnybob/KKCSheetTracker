mod catalog;
mod codec;
mod publisher;

use anyhow::{Context, Result, ensure};
use serde::Deserialize;
use std::{fs, path::PathBuf};

#[derive(Deserialize)]
struct CvConnection {
    db_server: String,
    db_name: String,
    #[serde(default)]
    db_user: String,
    #[serde(default)]
    db_password: String,
    root_dir: PathBuf,
}

fn main() -> Result<()> {
    let mut args = std::env::args_os().skip(1);
    let config = PathBuf::from(
        args.next()
            .context("Expected a CV connection config path")?,
    );
    let graphics = PathBuf::from(args.next().context("Expected a CV Graphics directory")?);
    let cache = PathBuf::from(
        args.next()
            .context("Expected a local image cache directory")?,
    );
    let mut fixture = None;
    let mut mapping_source = None;
    while let Some(arg) = args.next() {
        if arg == "--mappings" {
            ensure!(mapping_source.is_none(), "--mappings was supplied twice");
            mapping_source = Some(PathBuf::from(
                args.next().context("Expected a PGM Sorting mapping path")?,
            ));
        } else {
            ensure!(fixture.is_none(), "Unexpected sync arguments");
            fixture = Some(PathBuf::from(arg));
        }
    }
    let settings: CvConnection =
        serde_json::from_slice(&fs::read(config)?).context("Invalid CV connection config")?;
    let mappings = match mapping_source {
        Some(source) => publisher::mappings::publish(&settings.root_dir, &source)
            .context("Could not sync PGM Sorting material mappings"),
        None => Ok(()),
    };
    let textures = (|| {
        let snapshot = match fixture {
            Some(path) => serde_json::from_slice(&fs::read(path)?)?,
            None => catalog::read(&settings)?,
        };
        publisher::publish(&settings.root_dir, &graphics, &cache, snapshot)
    })();
    match (mappings, textures) {
        (Err(mapping_error), Err(texture_error)) => {
            eprintln!("{mapping_error:#}");
            Err(texture_error)
        }
        (Err(error), _) | (_, Err(error)) => Err(error),
        (Ok(()), Ok(())) => Ok(()),
    }
}
