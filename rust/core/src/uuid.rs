//! Minimal UUID value (player IDs in the config), parsed like Java's `UUID.fromString`.

use std::fmt;
use std::str::FromStr;

use crate::error::InvalidArgument;

/// 128-bit UUID; `Display` gives the canonical lowercase form.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, PartialOrd, Ord)]
pub struct Uuid(u128);

impl Uuid {
    pub const fn from_u128(value: u128) -> Self {
        Self(value)
    }

    pub const fn as_u128(self) -> u128 {
        self.0
    }

    /// Parses like Java's `UUID.fromString`: five dash-separated hex groups, at most 36
    /// characters; groups may be shorter than canonical and are masked to their width.
    pub fn parse(s: &str) -> Result<Self, InvalidArgument> {
        let invalid = || InvalidArgument::new(format!("Invalid UUID string: {s}"));
        if s.encode_utf16().count() > 36 {
            return Err(InvalidArgument::new("UUID string too large"));
        }
        let parts: Vec<&str> = s.split('-').collect();
        if parts.len() != 5 {
            return Err(invalid());
        }
        // Long.parseLong(part, 16): optional '+', hex digits, must fit into a signed long
        let group = |part: &str, mask: u64| -> Result<u64, InvalidArgument> {
            i64::from_str_radix(part, 16)
                .map(|v| (v as u64) & mask)
                .map_err(|_| invalid())
        };
        let mut most = group(parts[0], 0xffff_ffff)?;
        most = (most << 16) | group(parts[1], 0xffff)?;
        most = (most << 16) | group(parts[2], 0xffff)?;
        let mut least = group(parts[3], 0xffff)?;
        least = (least << 48) | group(parts[4], 0xffff_ffff_ffff)?;
        Ok(Self((u128::from(most) << 64) | u128::from(least)))
    }
}

impl FromStr for Uuid {
    type Err = InvalidArgument;

    fn from_str(s: &str) -> Result<Self, Self::Err> {
        Self::parse(s)
    }
}

impl fmt::Display for Uuid {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        let v = self.0;
        write!(
            f,
            "{:08x}-{:04x}-{:04x}-{:04x}-{:012x}",
            (v >> 96) as u32,
            (v >> 80) as u16,
            (v >> 64) as u16,
            (v >> 48) as u16,
            (v as u64) & 0xffff_ffff_ffff
        )
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn canonical_round_trip() {
        let s = "0f6c1b4e-7b5e-4b2c-9a0e-3d1f2a4b5c6d";
        assert_eq!(Uuid::parse(s).unwrap().to_string(), s);
        assert_eq!(Uuid::parse(&s.to_uppercase()).unwrap().to_string(), s);
    }

    #[test]
    fn lenient_like_java() {
        assert_eq!(
            Uuid::parse("1-2-3-4-5").unwrap().to_string(),
            "00000001-0002-0003-0004-000000000005"
        );
    }

    #[test]
    fn rejects_invalid() {
        for s in [
            "kein-uuid",
            "",
            "1-2-3-4",
            "1-2-3-4-5-6",
            "g-2-3-4-5",
            "1--3-4-5",
        ] {
            assert!(Uuid::parse(s).is_err(), "{s}");
        }
        assert!(Uuid::parse("0f6c1b4e-7b5e-4b2c-9a0e-3d1f2a4b5c6d0").is_err());
    }
}
