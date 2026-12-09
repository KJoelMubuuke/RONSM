package com.learningplatform.bootstrap;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Clean Architecture and module-boundary rules, checked on the import statements of every main source file.
 * A failing test lists each offending file and import, so the fix is easy to find.
 * See docs/architecture.md for why each rule exists.
 */
class ArchitectureTest {

    private static final String BASE = "com.learningplatform.";
    private static final Pattern IMPORT = Pattern.compile("^import\\s+(?:static\\s+)?([\\w.]+)", Pattern.MULTILINE);
    private static final List<SourceFile> SOURCES = mainSources();

    /** One production .java file: its module (package name, e.g. "sharedkernel"), its layer and its imports. */
    private record SourceFile(String module, String layer, Path path, List<String> imports) {

        String describe(String importedName) {
            return ProjectLayout.root().relativize(path) + " imports " + importedName;
        }
    }

    private static List<SourceFile> mainSources() {
        List<SourceFile> files = new ArrayList<>();
        for (String moduleFolder : ProjectLayout.modules()) {
            String module = moduleFolder.replace("-", "");
            Path sources = ProjectLayout.root().resolve(moduleFolder).resolve("src/main/java");
            if (!Files.isDirectory(sources)) {
                continue;
            }
            try (Stream<Path> paths = Files.walk(sources)) {
                paths.filter(path -> path.toString().endsWith(".java")).forEach(path -> {
                    String code = ProjectLayout.read(path);
                    List<String> imports = IMPORT.matcher(code).results().map(match -> match.group(1)).toList();
                    files.add(new SourceFile(module, layerOf(sources.relativize(path), module), path, imports));
                });
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return files;
    }

    /** com/learningplatform/content/application/port/X.java gives "application". */
    private static String layerOf(Path relative, String module) {
        String packagePath = relative.getParent().toString().replace('\\', '/').replace('/', '.');
        String inModule = packagePath.substring((BASE + module).length());
        return inModule.isEmpty() ? "" : inModule.substring(1).split("\\.")[0];
    }

    private static String moduleOf(String importedName) {
        return importedName.substring(BASE.length()).split("\\.")[0];
    }

    private static List<String> violations(java.util.function.BiPredicate<SourceFile, String> isViolation) {
        List<String> found = new ArrayList<>();
        for (SourceFile file : SOURCES) {
            for (String imported : file.imports()) {
                if (isViolation.test(file, imported)) {
                    found.add(file.describe(imported));
                }
            }
        }
        return found;
    }

    @Test
    void theSourcesWereFound() {
        assertFalse(SOURCES.isEmpty(), "No sources found under " + ProjectLayout.root());
    }

    /**
     * Component boundaries: a module sees only the api package of another module. Bootstrap wires everything, so it
     * is exempt; the REST adapter has its own, narrower rule below.
     */
    @Test
    void modulesUseEachOtherOnlyThroughTheirApiPackages() {
        assertEquals(List.of(), violations((file, imported) -> {
            if (!imported.startsWith(BASE) || file.module().equals("bootstrap") || file.module().equals("restapi")) {
                return false;
            }
            String other = moduleOf(imported);
            boolean sameModule = other.equals(file.module());
            boolean sharedKernel = other.equals("sharedkernel");
            return !sameModule && !sharedKernel && !imported.startsWith(BASE + other + ".api.");
        }));
    }

    /**
     * The REST adapter only drives use cases: it may call a module's application services and their commands and
     * views, and use its api types, but never its domain objects, its ports or its adapters.
     */
    @Test
    void theRestApiCallsUseCasesOnly() {
        assertEquals(List.of(), violations((file, imported) -> {
            if (!file.module().equals("restapi") || !imported.startsWith(BASE)) {
                return false;
            }
            String other = moduleOf(imported);
            if (other.equals("restapi") || other.equals("sharedkernel")) {
                return false;
            }
            boolean api = imported.startsWith(BASE + other + ".api.");
            boolean useCase = imported.startsWith(BASE + other + ".application.")
                    && !imported.startsWith(BASE + other + ".application.port.");
            return !api && !useCase;
        }));
    }

    /**
     * Each HTTP request is one database transaction: a request that fails part-way keeps none of its changes, and a
     * completed purchase is never stored without its entitlement (SRS 7.3, FR-070).
     */
    @Test
    void everyControllerRunsEachRequestInOneTransaction() {
        List<SourceFile> controllers = SOURCES.stream()
                .filter(file -> file.module().equals("restapi"))
                .filter(file -> ProjectLayout.read(file.path()).contains("\n@RestController\n"))
                .toList();
        assertFalse(controllers.isEmpty(), "No REST controllers found");

        List<String> notTransactional = controllers.stream()
                .filter(file -> !file.imports().contains("org.springframework.transaction.annotation.Transactional")
                        || !ProjectLayout.read(file.path()).contains("\n@Transactional\n"))
                .map(file -> ProjectLayout.root().relativize(file.path()).toString())
                .toList();

        assertEquals(List.of(), notTransactional);
    }

    /** The shared kernel is the most stable module: it depends on no other module. */
    @Test
    void theSharedKernelDependsOnNoOtherModule() {
        assertEquals(List.of(), violations((file, imported) -> file.module().equals("sharedkernel")
                && imported.startsWith(BASE) && !moduleOf(imported).equals("sharedkernel")));
    }

    /** Clean Architecture dependency rule: the domain knows nothing about use cases or adapters. */
    @Test
    void theDomainDoesNotDependOnApplicationOrInfrastructure() {
        assertEquals(List.of(), violations((file, imported) -> file.layer().equals("domain")
                && (imported.startsWith(BASE + file.module() + ".application")
                || imported.startsWith(BASE + file.module() + ".infrastructure"))));
    }

    /** Use cases talk to ports, never to the adapters that implement them. */
    @Test
    void theApplicationLayerDoesNotDependOnInfrastructure() {
        assertEquals(List.of(), violations((file, imported) -> file.layer().equals("application")
                && imported.startsWith(BASE + file.module() + ".infrastructure")));
    }

    /** The api is what other modules compile against, so it must not drag the module's internals with it. */
    @Test
    void theApiExposesNoInternals() {
        assertEquals(List.of(), violations((file, imported) -> file.layer().equals("api")
                && imported.startsWith(BASE + file.module() + ".")
                && !imported.startsWith(BASE + file.module() + ".api.")));
    }

    /** Domain and use cases stay plain Java, so frameworks can be added later only in adapters. */
    @Test
    void domainAndApplicationCodeUseNoFrameworks() {
        List<String> frameworks = List.of("javax.", "jakarta.", "org.springframework.", "java.sql.", "org.hibernate.");
        assertEquals(List.of(), violations((file, imported) ->
                (file.layer().equals("domain") || file.layer().equals("application"))
                        && frameworks.stream().anyMatch(imported::startsWith)));
    }
}
