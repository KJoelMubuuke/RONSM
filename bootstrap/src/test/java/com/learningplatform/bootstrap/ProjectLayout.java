package com.learningplatform.bootstrap;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the project's modules on disk, for the tests that check the architecture itself. */
final class ProjectLayout {

    private static final Pattern MODULE = Pattern.compile("<module>([^<]+)</module>");

    private ProjectLayout() {
    }

    /** The folder holding the parent pom.xml (Maven runs these tests from the bootstrap folder). */
    static Path root() {
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null) {
            Path pom = dir.resolve("pom.xml");
            if (Files.exists(pom) && read(pom).contains("<modules>")) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("Cannot find the parent pom.xml above " + Path.of("").toAbsolutePath());
    }

    /** Module folder names in the order the parent pom lists them, e.g. "shared-kernel". */
    static List<String> modules() {
        Matcher matcher = MODULE.matcher(read(root().resolve("pom.xml")));
        return matcher.results().map(result -> result.group(1).strip()).toList();
    }

    static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
