//! Holds the current config and reads/writes `config/borrowed_wings.json` (the Java mod's
//! `ConfigManager`). The file format is the core's `config_codec`, identical to the Java mod's.
use super::logic::{ModConfig, config_codec};
use mod_api::{ConfigFiles, ConfigPath};
use std::sync::{Arc, Mutex, MutexGuard};

pub const MOD_ID: &str = "borrowed_wings";
/// Relative to the game's `config/` folder, as `FabricLoader.getConfigDir()` in Java.
pub const FILE: &str = "borrowed_wings.json";

/// The file's text for a config: pretty JSON plus a final newline, as the Java mod writes it.
pub fn file_text(config: &ModConfig) -> String {
    config_codec::write(config) + "\n"
}

/// Where the config file lives (a double in the tests).
pub trait ConfigStore {
    /// The file's text; `None` when it does not exist.
    fn read(&self) -> Result<Option<String>, String>;
    fn write(&self, text: &str) -> Result<(), String>;
}

impl<T: ConfigStore + ?Sized> ConfigStore for std::sync::Arc<T> {
    fn read(&self) -> Result<Option<String>, String> {
        (**self).read()
    }
    fn write(&self, text: &str) -> Result<(), String> {
        (**self).write(text)
    }
}

/// `config/borrowed_wings.json` through Horizon's config-file service.
pub struct HostStore(pub &'static dyn ConfigFiles);

impl ConfigStore for HostStore {
    fn read(&self) -> Result<Option<String>, String> {
        let path = ConfigPath::new(FILE).map_err(|e| format!("{e:?}"))?;
        if self.0.stat(&path).map_err(|e| format!("{e:?}"))?.is_none() {
            return Ok(None);
        }
        let bytes = self.0.read(&path).map_err(|e| format!("{e:?}"))?;
        String::from_utf8(bytes)
            .map(Some)
            .map_err(|e| e.to_string())
    }

    fn write(&self, text: &str) -> Result<(), String> {
        let path = ConfigPath::new(FILE).map_err(|e| format!("{e:?}"))?;
        self.0
            .write(&path, text.as_bytes())
            .map_err(|e| format!("{e:?}"))
    }
}

/// The current config and a generation number that changes with every applied config, so the
/// flight state can start over (the Java listener's `STATE.clear()`).
#[derive(Debug)]
pub struct ConfigManager {
    inner: Mutex<(Arc<ModConfig>, u64)>,
}

impl Default for ConfigManager {
    fn default() -> Self {
        Self {
            inner: Mutex::new((Arc::new(ModConfig::default()), 0)),
        }
    }
}

impl ConfigManager {
    fn lock(&self) -> MutexGuard<'_, (Arc<ModConfig>, u64)> {
        self.inner.lock().unwrap_or_else(|e| e.into_inner())
    }

    pub fn get(&self) -> Arc<ModConfig> {
        self.lock().0.clone()
    }

    /// The config with its generation.
    pub fn current(&self) -> (Arc<ModConfig>, u64) {
        let guard = self.lock();
        (guard.0.clone(), guard.1)
    }

    /// Applies a config (new generation, even when equal: the Java mod's listeners run on
    /// every load).
    pub fn apply(&self, config: ModConfig) {
        let mut guard = self.lock();
        guard.0 = Arc::new(config);
        guard.1 += 1;
    }

    /// The game read the file (start, or a change on disk): applies it unless it is what is
    /// already applied (our own save also comes back this way). Returns the warnings.
    pub fn loaded(&self, text: &str) -> Vec<String> {
        let result = config_codec::parse(text);
        if *self.get() != result.config {
            self.apply(result.config);
        }
        result.warnings
    }

    /// Reads the file (writes the defaults when it is missing) and returns the warnings, as
    /// `/borrowedwings reload` does.
    pub fn load(&self, store: &dyn ConfigStore) -> Vec<String> {
        let mut warnings = Vec::new();
        let mut config = ModConfig::default();
        let mut missing = false;
        match store.read() {
            Ok(Some(text)) => {
                let result = config_codec::parse(&text);
                config = result.config;
                warnings.extend(result.warnings);
            }
            Ok(None) => missing = true,
            Err(e) => warnings.push(format!("Config not readable: {e}")),
        }
        for w in &warnings {
            log_warning(w);
        }
        self.apply(config);
        if missing {
            self.save(store);
        }
        warnings
    }

    /// Applies a new config and saves it.
    pub fn set(&self, config: ModConfig, store: &dyn ConfigStore) {
        self.apply(config);
        self.save(store);
    }

    pub fn save(&self, store: &dyn ConfigStore) {
        if let Err(e) = store.write(&file_text(&self.get())) {
            log_warning(&format!("Saving failed: {e}"));
        }
    }
}

/// The Java mod logs config warnings (`[Config] ...`). A mod on the plain API route has no
/// logger crate, so this goes to the game's standard error.
pub fn log_warning(message: &str) {
    eprintln!("[Borrowed Wings] [Config] {message}");
}

#[cfg(test)]
pub mod tests {
    use super::*;

    /// An in-memory config file.
    #[derive(Default, Debug)]
    pub struct MemoryStore(pub Mutex<Option<String>>);

    impl MemoryStore {
        pub fn with(text: &str) -> Self {
            Self(Mutex::new(Some(text.to_owned())))
        }
        pub fn text(&self) -> Option<String> {
            self.0.lock().unwrap().clone()
        }
    }

    impl ConfigStore for MemoryStore {
        fn read(&self) -> Result<Option<String>, String> {
            Ok(self.text())
        }
        fn write(&self, text: &str) -> Result<(), String> {
            *self.0.lock().unwrap() = Some(text.to_owned());
            Ok(())
        }
    }

    #[test]
    fn missing_file_is_written_with_defaults() {
        let store = MemoryStore::default();
        let m = ConfigManager::default();
        assert!(m.load(&store).is_empty());
        assert_eq!(store.text(), Some(file_text(&ModConfig::default())));
        assert!(store.text().unwrap().ends_with("}\n"));
    }

    #[test]
    fn invalid_values_warn_and_keep_the_file() {
        let store = MemoryStore::with(r#"{"mode": "GOLD", "sinkSeconds": 2}"#);
        let m = ConfigManager::default();
        let warnings = m.load(&store);
        assert_eq!(warnings.len(), 1);
        assert_eq!(m.get().sink_seconds(), 2.0);
        // An existing file is not rewritten on load.
        assert_eq!(
            store.text().as_deref(),
            Some(r#"{"mode": "GOLD", "sinkSeconds": 2}"#)
        );
    }

    #[test]
    fn every_apply_is_a_new_generation_but_an_equal_reload_is_not() {
        let m = ConfigManager::default();
        let (_, g0) = m.current();
        m.apply(ModConfig::default());
        let (_, g1) = m.current();
        assert_ne!(g0, g1);
        m.loaded(&file_text(&ModConfig::default()));
        assert_eq!(m.current().1, g1);
        m.loaded(r#"{"sinkSeconds": 1}"#);
        assert_ne!(m.current().1, g1);
    }
}
