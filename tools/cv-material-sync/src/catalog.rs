use crate::CvConnection;
use anyhow::{Context, Result};
use odbc_api::{ConnectionOptions, Cursor, Environment};
use serde_json::Value;

pub fn read(settings: &CvConnection) -> Result<Value> {
    fn quote(value: &str) -> String {
        format!("{{{}}}", value.replace('}', "}}"))
    }
    let auth = if settings.db_user.is_empty() {
        "Trusted_Connection=yes;".to_owned()
    } else {
        format!(
            "UID={};PWD={};",
            quote(&settings.db_user),
            quote(&settings.db_password)
        )
    };
    let env = Environment::new()?;
    let connection = env.connect_with_connection_string(
        &format!("Driver={{ODBC Driver 17 for SQL Server}};Server={};Database={};TrustServerCertificate=yes;{auth}",
            quote(&settings.db_server), quote(&settings.db_name)),
        ConnectionOptions { login_timeout_sec: Some(15), ..Default::default() },
    ).context("Could not connect to the CV catalog")?;
    let mut cursor = connection
        .execute(include_str!("catalog.sql"), (), Some(60))?
        .context("CV returned no material catalog")?;
    let mut wide = Vec::new();
    while let Some(mut row) = cursor.next_row()? {
        let mut chunk = Vec::new();
        row.get_wide_text(1, &mut chunk)?;
        wide.extend(chunk);
    }
    Ok(serde_json::from_str(&String::from_utf16_lossy(&wide))?)
}
