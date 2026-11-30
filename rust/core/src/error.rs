//! Error type for invalid arguments (the Java code throws `IllegalArgumentException`).

use std::fmt;

/// An argument or configuration value was rejected; the message explains why.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct InvalidArgument(pub String);

impl InvalidArgument {
    pub(crate) fn new(message: impl Into<String>) -> Self {
        Self(message.into())
    }

    /// Human-readable description.
    pub fn message(&self) -> &str {
        &self.0
    }
}

impl fmt::Display for InvalidArgument {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.write_str(&self.0)
    }
}

impl std::error::Error for InvalidArgument {}

/// Requires a finite value `>= 0`.
pub(crate) fn require_non_negative(name: &str, value: f64) -> Result<(), InvalidArgument> {
    if !value.is_finite() || value < 0.0 {
        return Err(InvalidArgument::new(format!(
            "{name} must be finite and >= 0: {}",
            super::jmath::double_to_string(value)
        )));
    }
    Ok(())
}
