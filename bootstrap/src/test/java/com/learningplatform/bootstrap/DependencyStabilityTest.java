package com.learningplatform.bootstrap;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Component dependency principles, checked on the Maven poms:
 * <ul>
 *     <li>ADP (Acyclic Dependencies Principle): no cycles between modules;</li>
 *     <li>SDP (Stable Dependencies Principle): depend in the direction of stability, where
 *     instability I = Ce / (Ca + Ce), Ce = modules this one uses and Ca = modules that use this one.</li>
 * </ul>
 * The computed table is in the failure message, and in docs/architecture.md.
 */
class DependencyStabilityTest {

    private static final Pattern DEPENDENCY = Pattern.compile(
            "<dependency>\\s*<groupId>com\\.learningplatform</groupId>\\s*<artifactId>([^<]+)</artifactId>");
    private static final Map<String, List<String>> USES = readDependencies();

    private static Map<String, List<String>> readDependencies() {
        Map<String, List<String>> uses = new LinkedHashMap<>();
        for (String module : ProjectLayout.modules()) {
            String pom = ProjectLayout.read(ProjectLayout.root().resolve(module).resolve("pom.xml"));
            int start = pom.indexOf("<dependencies>");
            String dependencies = start < 0 ? "" : pom.substring(start, pom.indexOf("</dependencies>"));
            Matcher matcher = DEPENDENCY.matcher(dependencies);
            uses.put(module, matcher.results().map(result -> result.group(1)).toList());
        }
        return uses;
    }

    private static double instability(String module) {
        long ce = USES.get(module).size();
        long ca = USES.values().stream().filter(list -> list.contains(module)).count();
        return ca + ce == 0 ? 0 : (double) ce / (ca + ce);
    }

    private static String table() {
        StringBuilder text = new StringBuilder("\nmodule          I\n");
        USES.keySet().forEach(module -> text.append("%-15s %.3f%n".formatted(module, instability(module))));
        return text.toString();
    }

    @Test
    void everyModuleWasRead() {
        assertEquals(11, USES.size(), USES.keySet().toString());
    }

    @Test
    void dependenciesPointTowardsMoreStableModules() { // SDP
        List<String> violations = new ArrayList<>();
        USES.forEach((module, used) -> used.forEach(dependency -> {
            if (instability(dependency) > instability(module)) {
                violations.add("%s (I=%.3f) depends on less stable %s (I=%.3f)".formatted(
                        module, instability(module), dependency, instability(dependency)));
            }
        }));
        assertEquals(List.of(), violations, table());
    }

    @Test
    void thereAreNoDependencyCycles() { // ADP (Maven also refuses cycles; this test explains it)
        for (String module : USES.keySet()) {
            assertTrue(cycleFrom(module, module, new HashSet<>()).isEmpty(),
                    "Cycle: " + cycleFrom(module, module, new HashSet<>()));
        }
    }

    private static List<String> cycleFrom(String start, String current, Set<String> visited) {
        for (String next : USES.getOrDefault(current, List.of())) {
            if (next.equals(start)) {
                return List.of(current, next);
            }
            if (visited.add(next)) {
                List<String> rest = cycleFrom(start, next, visited);
                if (!rest.isEmpty()) {
                    List<String> path = new ArrayList<>(List.of(current));
                    path.addAll(rest);
                    return path;
                }
            }
        }
        return List.of();
    }

    @Test
    void theSharedKernelIsMaximallyStableAndBootstrapMaximallyUnstable() {
        assertEquals(0.0, instability("shared-kernel"), table());
        assertEquals(1.0, instability("bootstrap"), table());
    }

    @Test
    void onlyBootstrapDependsOnEveryModule() { // the composition root is the only place that sees everything
        List<String> others = USES.keySet().stream().filter(module -> !module.equals("bootstrap")).toList();
        assertEquals(Set.copyOf(others), Set.copyOf(USES.get("bootstrap")));
        USES.forEach((module, used) -> assertTrue(!used.contains("bootstrap"), module + " must not depend on bootstrap"));
    }
}
