package graphbuilderplugins.impl;

import graphbuilderplugins.api.GraphBuildTarget;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CppSourcesGraphBuilderPluginTest {

    @Test
    void shouldParseIncludesFromTxxFiles() throws IOException {
        Path root = Files.createTempDirectory("cpp-plugin-txx-");
        Path src = root.resolve("src");
        Files.createDirectories(src);

        write(src.resolve("Main.cpp"), "#include \"math/Add.txx\"\n");
        write(src.resolve("math/Add.txx"), "#include \"Core.h\"\n");
        write(src.resolve("Core.h"), "// header\n");

        TestGraphBuildTarget target = runPlugin(List.of(src.toString()));

        assertTrue(target.goodNodes.contains("Main.cpp"));
        assertTrue(target.goodNodes.contains("math/Add.txx"));
        assertTrue(target.goodNodes.contains("Core.h"));
        assertTrue(target.edges.contains("Main.cpp->math/Add.txx"));
        assertTrue(target.edges.contains("math/Add.txx->Core.h"));
    }

    @Test
    void shouldRelateIncludersOfHeaderToItsImplementations() throws IOException {
        Path root = Files.createTempDirectory("cpp-plugin-implementation-");
        Path src = root.resolve("src");
        Files.createDirectories(src);

        write(src.resolve("Main.cpp"), "#include \"math/Vector.h\"\n#include \"math/List.h\"\n");
        write(src.resolve("Main.c"), "#include \"math/Vector.h\"\n");
        write(src.resolve("Other.h"), "#include \"math/Vector.h\"\n#include <cmath>\n");
        write(src.resolve("math/Vector.h"), "// header\n");
        write(src.resolve("math/Vector.cpp"), "#include \"math/Vector.h\"\n");
        write(src.resolve("math/List.h"), "// header\n");
        write(src.resolve("math/List.txx"), "#include \"math/List.h\"\n");
        write(src.resolve("math/List.cpp"), "#include \"math/List.txx\"\n");
        write(src.resolve("Alone.h"), "// no implementation\n");
        write(src.resolve("UsesAlone.cpp"), "#include \"Alone.h\"\n");

        TestGraphBuildTarget target = runPlugin(List.of(src.toString()));

        assertTrue(target.edges.contains("Main.cpp->math/Vector.cpp"));
        assertTrue(target.edges.contains("Main.c->math/Vector.cpp"));
        assertTrue(target.edges.contains("Main.cpp->math/List.cpp"));
        assertTrue(target.edges.contains("Main.cpp->math/List.txx"));
        assertTrue(target.edges.contains("Other.h->math/Vector.h"));
        assertFalse(target.edges.contains("Other.h->math/Vector.cpp"));
        // No self relation for the implementation that includes its own header
        assertFalse(target.edges.contains("math/Vector.cpp->math/Vector.cpp"));
        assertFalse(target.edges.contains("math/List.txx->math/List.txx"));
        assertTrue(target.edges.contains("math/List.txx->math/List.h"));
        assertFalse(target.edges.contains("math/List.txx->math/List.cpp"));
        // Headers without implementation and external includes add nothing
        assertFalse(target.edges.stream().anyMatch(edge -> edge.startsWith("UsesAlone.cpp->") && !edge.endsWith("Alone.h")));
        assertFalse(target.edges.contains("Other.h->cmath.cpp"));
    }

    @Test
    void shouldFindLevelSoundsThroughTheViewerImplementation(@TempDir Path src) throws IOException {
        write(src.resolve("DoomPreviewLevels.cpp"), "#include \"viewer/DoomMapViewer.h\"\n");
        write(src.resolve("viewer/DoomMapViewer.h"), "class LevelAudio;\n");
        write(src.resolve("viewer/DoomMapViewer.cpp"),
                "#include \"viewer/DoomMapViewer.h\"\n#include \"viewer/LevelAudio.h\"\n");
        write(src.resolve("viewer/LevelAudio.h"), "#include \"viewer/LevelSounds.h\"\n");
        write(src.resolve("viewer/LevelSounds.h"), "// header\n");
        write(src.resolve("viewer/LevelSounds.cpp"), "#include \"viewer/LevelSounds.h\"\n");

        TestGraphBuildTarget target = runPlugin(List.of(src.toString()));

        assertTrue(target.edges.contains("DoomPreviewLevels.cpp->viewer/DoomMapViewer.cpp"));
        assertTrue(target.edges.contains("DoomPreviewLevels.cpp->viewer/LevelSounds.cpp"));
        assertFalse(target.edges.contains("DoomPreviewLevels.cpp->viewer/LevelSounds.h"));
        assertFalse(target.edges.contains("viewer/LevelAudio.h->viewer/LevelSounds.cpp"));
    }

    @Test
    void shouldFollowCyclesWithoutRepeatingImplementationRelations() {
        Set<String> nodes = new LinkedHashSet<>(List.of("A.c", "A.h", "B.h", "B.cpp", "C.h", "C.c"));
        List<CppSourcesGraphBuilderPlugin.Relation> relations = new ArrayList<>(List.of(
                new CppSourcesGraphBuilderPlugin.Relation("A.c", "B.h"),
                new CppSourcesGraphBuilderPlugin.Relation("A.c", "B.cpp"),
                new CppSourcesGraphBuilderPlugin.Relation("A.c", "C.h"),
                new CppSourcesGraphBuilderPlugin.Relation("B.cpp", "C.h"),
                new CppSourcesGraphBuilderPlugin.Relation("C.c", "A.h"),
                new CppSourcesGraphBuilderPlugin.Relation("A.h", "B.h")));

        CppSourcesGraphBuilderPlugin.addImplementationRelations(nodes, relations);

        assertEquals(1, countRelation(relations, "A.c", "B.cpp"));
        assertEquals(1, countRelation(relations, "A.c", "C.c"));
        assertEquals(1, countRelation(relations, "B.cpp", "A.c"));
        assertEquals(0, countRelation(relations, "A.c", "A.c"));
        assertEquals(0, countRelation(relations, "B.cpp", "B.cpp"));
        assertEquals(0, countRelation(relations, "C.c", "C.c"));
    }

    private long countRelation(List<CppSourcesGraphBuilderPlugin.Relation> relations, String source, String target) {
        return relations.stream().filter(new CppSourcesGraphBuilderPlugin.Relation(source, target)::equals).count();
    }

    private TestGraphBuildTarget runPlugin(List<String> inputFolders) {
        CppSourcesGraphBuilderPlugin plugin = new CppSourcesGraphBuilderPlugin();
        TestGraphBuildTarget target = new TestGraphBuildTarget();
        plugin.build(target, inputFolders);
        return target;
    }

    private void write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private static final class TestGraphBuildTarget implements GraphBuildTarget {
        private final Set<String> goodNodes = new LinkedHashSet<>();
        private final Set<String> edges = new LinkedHashSet<>();

        @Override
        public void addNode(String name) {
            goodNodes.add(name);
        }

        @Override
        public void addBadNode(String name) {
        }

        @Override
        public void addDependency(String fromNodeName, String toNodeName) {
            edges.add(fromNodeName + "->" + toNodeName);
        }

        @Override
        public List<String> listNodeNames() {
            return new ArrayList<>(goodNodes);
        }
    }
}
