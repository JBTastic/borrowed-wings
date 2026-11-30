//! Chat and action bar texts: translation keys with an English fallback, as the Java mod's
//! `Component.translatableWithFallback`. The keys are in `assets/borrowed_wings/lang/`.
use mod_api::Text;
use mod_api::text::{TextContent, TextStyle};

/// A translatable text with a fallback template (`%s` placeholders).
pub fn tr(key: &str, fallback: &str, arguments: Vec<Text>) -> Text {
    Text::new(TextContent::Translatable {
        key: key.to_owned(),
        fallback: Some(fallback.to_owned()),
        arguments,
    })
}

/// A literal text.
pub fn lit(value: impl Into<String>) -> Text {
    Text::literal(value)
}

/// The text in red, as vanilla shows a command's failure.
pub fn failure(text: Text) -> Text {
    let mut style = TextStyle::default();
    style.color = Some("red".to_owned());
    text.with_style(style)
}

/// The text as an English client without the language file would show it: the fallback
/// templates filled in. Used by the tests.
#[cfg(test)]
pub fn plain(text: &Text) -> String {
    let mut out = match &text.content {
        TextContent::Literal(s) => s.clone(),
        TextContent::Translatable {
            key,
            fallback,
            arguments,
        } => {
            let template = fallback.as_deref().unwrap_or(key);
            let mut args = arguments.iter().map(plain);
            let mut s = String::new();
            let mut rest = template;
            while let Some(i) = rest.find("%s") {
                s.push_str(&rest[..i]);
                s.push_str(&args.next().unwrap_or_default());
                rest = &rest[i + 2..];
            }
            s.push_str(rest);
            s
        }
        _ => String::new(),
    };
    for child in &text.children {
        out.push_str(&plain(child));
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn plain_fills_the_fallback() {
        let t = tr(
            "command.borrowed_wings.cost_line",
            "  %s: %s (default %s)",
            vec![lit("a"), tr("x", "%s XP points", vec![lit("2")]), lit("c")],
        );
        assert_eq!(plain(&t), "  a: 2 XP points (default c)");
    }

    #[test]
    fn failure_is_red() {
        let t = failure(lit("no"));
        assert_eq!(t.style.color.as_deref(), Some("red"));
        assert_eq!(plain(&t), "no");
    }
}
