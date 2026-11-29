package io.github.jbtastic.borrowedwings.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Liest die gemeinsamen Testfaelle aus spec/ (Pfad kommt aus Gradle). */
final class Spec {
	private Spec() {
	}

	static JsonObject load(String file) {
		String dir = System.getProperty("spec.dir");
		if (dir == null) {
			throw new IllegalStateException("System-Property spec.dir fehlt");
		}
		try {
			return JsonParser.parseString(Files.readString(Path.of(dir, file))).getAsJsonObject();
		} catch (IOException e) {
			throw new IllegalStateException("Spec-Datei nicht lesbar: " + file, e);
		}
	}

	/** Zahl, die auch als "NaN"/"Infinity"-String angegeben sein darf. */
	static double num(JsonElement e) {
		if (e.getAsJsonPrimitive().isString()) {
			return Double.parseDouble(e.getAsString());
		}
		return e.getAsDouble();
	}
}
