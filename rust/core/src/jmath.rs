//! Java `Math` semantics where Rust's standard functions differ.

/// `Math.max(double, double)`: NaN wins, `0.0` is larger than `-0.0`.
pub(crate) fn max(a: f64, b: f64) -> f64 {
    if a.is_nan() || b.is_nan() {
        return f64::NAN;
    }
    if a == 0.0 && b == 0.0 {
        return if a.is_sign_negative() { b } else { a };
    }
    if a >= b { a } else { b }
}

/// `Math.min(double, double)`: NaN wins, `-0.0` is smaller than `0.0`.
pub(crate) fn min(a: f64, b: f64) -> f64 {
    if a.is_nan() || b.is_nan() {
        return f64::NAN;
    }
    if a == 0.0 && b == 0.0 {
        return if a.is_sign_negative() { a } else { b };
    }
    if a <= b { a } else { b }
}

/// `(long) Math.floor(x)`: saturating, NaN becomes 0 (same as Rust's `as` cast).
pub(crate) fn floor_to_long(x: f64) -> i64 {
    x.floor() as i64
}

/// `(long) Math.ceil(x)`.
pub(crate) fn ceil_to_long(x: f64) -> i64 {
    x.ceil() as i64
}

/// `Math.round(double)`: rounds half up (towards positive infinity), saturating, NaN becomes 0.
///
/// Computed without the `floor(x + 0.5)` error for values like 0.49999999999999994.
pub(crate) fn round(x: f64) -> i64 {
    if x.is_nan() {
        return 0;
    }
    let f = x.floor();
    // x - floor(x) is exact for all finite doubles
    let r = if x - f >= 0.5 { f + 1.0 } else { f };
    r as i64
}

/// `Math.copySign(magnitude, sign)`.
pub(crate) fn copy_sign(magnitude: f64, sign: f64) -> f64 {
    magnitude.copysign(sign)
}

/// Close to Java's `Double.toString` for messages ("3.0", "NaN", "Infinity").
pub(crate) fn double_to_string(v: f64) -> String {
    if v.is_nan() {
        "NaN".to_owned()
    } else if v.is_infinite() {
        if v > 0.0 { "Infinity" } else { "-Infinity" }.to_owned()
    } else {
        format!("{v:?}")
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn round_like_java() {
        assert_eq!(round(0.49999999999999994), 0);
        assert_eq!(round(0.5), 1);
        assert_eq!(round(-0.5), 0);
        assert_eq!(round(-1.5), -1);
        assert_eq!(round(2.5), 3);
        assert_eq!(round(f64::NAN), 0);
        assert_eq!(round(1e300), i64::MAX);
        assert_eq!(round(-1e300), i64::MIN);
    }

    #[test]
    fn max_min_like_java() {
        assert!(max(f64::NAN, 1.0).is_nan());
        assert!(max(-0.0, 0.0).is_sign_positive());
        assert!(max(0.0, -0.0).is_sign_positive());
        assert!(min(0.0, -0.0).is_sign_negative());
        assert_eq!(max(1.0, 2.0), 2.0);
        assert_eq!(min(1.0, 2.0), 1.0);
    }
}
