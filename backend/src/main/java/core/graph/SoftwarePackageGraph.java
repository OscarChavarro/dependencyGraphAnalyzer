package core.graph;

import core.OutputFormats;
import core.grouper.SoftwarePackageGroup;
import core.exporters.DotWriter;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.List;
import java.util.Set;
import java.util.StringTokenizer;
import core.graph.DirectedPackageGraphOperations;
import core.graph.JGraphTPackageGraphOperations;
import core.graph.PackageEdge;
import vsdk.toolkit.io.PersistenceElement;

public class SoftwarePackageGraph {
    private static final Path CLEAN_RELATIONS_GRAPH_PATH = Path.of("output", "cleanRelationsGraph.txt");
    /** Groups with more nodes than this are listed in columns instead of drawn as a graph. */
    private static final int MAX_PRACTICAL_GRAPH_SIZE = 500;
    /**
     * Approximate ratio between the height of a column, in rows, and its width, in rows: picks
     * the column count that keeps the summary of a large group roughly square.
     */
    private static final double SUMMARY_ROWS_PER_COLUMN_WIDTH = 18.0;
    private static final List<String> PER_GROUP_OUTPUT_DIRECTORIES =
        List.of("dot", "svg", "png", "txt", "cleansh", "tops", "installsh");
    private final ArrayList<SoftwarePackageNode> nodes;
    private final Hashtable<String, SoftwarePackageNode> nodeIndex;
    private final DirectedPackageGraphOperations graph;
    private boolean singleGroupStructure;

    public SoftwarePackageGraph() {
        nodes = new ArrayList<>();
        nodeIndex = new Hashtable<>();
        graph = new JGraphTPackageGraphOperations();
    }

    private String normalizeFilename(String in) {
        String out = "";
        char c;
        int i;
        int n = in.length();

        for (i = 0; i < n; i++) {
            if (in.charAt(i) != '[') {
                break;
            }
        }

        for (; i < n; i++) {
            c = in.charAt(i);
            if (c == ']') {
                break;
            }
            out = out + c;
        }

        return out.toLowerCase();
    }

    public SoftwarePackageNode addNode(String name) {
        SoftwarePackageNode n = nodeIndex.get(name);
        if (n != null) {
            return n;
        }

        n = new SoftwarePackageNode(name);
        nodes.add(n);
        nodeIndex.put(name, n);
        graph.addVertex(n);
        return n;
    }

    public void addBadNode(String name) {
        SoftwarePackageNode n = nodeIndex.get(name);
        if (n != null) {
            n.markAsBad();
            return;
        }
        n = new SoftwarePackageNode(name);
        n.markAsBad();
        nodes.add(n);
        nodeIndex.put(name, n);
        graph.addVertex(n);
    }

    public SoftwarePackageNode searchNodeByName(String n) {
        return nodeIndex.get(n);
    }

    public ArrayList<SoftwarePackageNode> getNodes() {
        return nodes;
    }

    public Set<PackageEdge> getEdges() {
        return graph.edges();
    }

    public boolean addDependency(SoftwarePackageNode from, SoftwarePackageNode to) {
        if (from == null || to == null) {
            return false;
        }
        boolean added = graph.addEdge(from, to);
        if (added) {
            from.addChild(to);
        }
        return added;
    }

    private void removeDependency(SoftwarePackageNode from, SoftwarePackageNode to) {
        if (graph.removeEdge(from, to)) {
            from.getChildren().remove(to);
        }
    }

    public void labelLastGroup(ArrayList<SoftwarePackageGroup> groups) {
        SoftwarePackageGroup last = groups.get(groups.size() - 1);
        markVariants(last, groups);
    }

    public void markVariants(SoftwarePackageGroup general, ArrayList<SoftwarePackageGroup> groups) {
        for (SoftwarePackageNode n : general.list) {
            n.setVariant(false);
            for (SoftwarePackageGroup g : groups) {
                if (n.getName().contains(g.header.getName())) {
                    if (g.areAllSources()) {
                        n.setVariant(true);
                    }
                    break;
                }
            }
        }
    }

    public void exportDotNode(OutputStream os, SoftwarePackageNode node, boolean indent) throws Exception {
        if (node.getName().startsWith("_[")
                && !node.getName().startsWith("_[00")
                && !singleGroupStructure
                && graph.outDegreeOf(node) <= 0) {
            return;
        }

        String n = "    \"" + node.getName() + "\"";
        if (indent) {
            n = "        \"" + node.getName() + "\"";
        }

        String shape = ",fontsize=10";
        if (node.getName().startsWith("[")) {
            shape = ",shape=polygon,sides=4";
        } else if (node.getName().startsWith("*")) {
            shape = ",shape=polygon,sides=6";
        }

        if (node.getBoldName()) {
            shape += ",peripheries=2";
        }

        if (!indent && !node.getIsBad() && node.getSource()) {
            System.out.println("TOP LEVEL NODE: " + node.getName());
        }
        n = n + nodeStyle(nodeFillColor(node), shape);
        PersistenceElement.writeAsciiLine(os, n);
    }

    private static String nodeFillColor(SoftwarePackageNode node) {
        if (node.getIsBad()) {
            return DotColorPalette.BAD_NODE_FILL;
        }
        if (node.getSource()) {
            return DotColorPalette.TOP_LEVEL_NODE_FILL;
        }
        if (node.getSink()) {
            return DotColorPalette.SINK_NODE_FILL;
        }
        if (node.getName().startsWith("_[") && node.getVariant()) {
            return DotColorPalette.VARIANT_NODE_FILL;
        }
        return DotColorPalette.INTERMEDIATE_NODE_FILL;
    }

    private static String nodeStyle(String fillColor, String shape) {
        return " [style=filled,color=" + DotColorPalette.OUTLINE + ",fillcolor=" + fillColor + shape + "];";
    }

    private void exportDotNodes(OutputStream os, SoftwarePackageGroup g, int i) throws Exception {
        PersistenceElement.writeAsciiLine(os, "    subgraph cluster" + i + " {");
        PersistenceElement.writeAsciiLine(os, "        color=" + DotColorPalette.OUTLINE + ";");
        PersistenceElement.writeAsciiLine(os, "        fillcolor=" + DotColorPalette.GROUP_CLUSTER_FILL + ";");
        PersistenceElement.writeAsciiLine(os, "        style=\"filled,bold\";");
        exportDotNode(os, g.header, true);
        g.header.setGroup(true);

        for (SoftwarePackageNode node : g.list) {
            exportDotNode(os, node, true);
            node.setGroup(true);
        }
        PersistenceElement.writeAsciiLine(os, "    }");
        PersistenceElement.writeAsciiLine(os, "    ");
    }

    /**
     * Writes a group too large to draw as a graph ({@link #MAX_PRACTICAL_GRAPH_SIZE} nodes or
     * more) as a few large boxes laid out as columns, each one listing the names of its nodes.
     * No arcs are written, so Graphviz only has to place a handful of boxes instead of laying
     * out hundreds of nodes and thousands of edges. Each name keeps the fill color of its node.
     */
    private void exportDotColumnsSummary(OutputStream os, SoftwarePackageGroup group) throws Exception {
        List<SoftwarePackageNode> members = new ArrayList<>(group.list);
        members.sort(Comparator.comparing(SoftwarePackageNode::getName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(SoftwarePackageNode::getName));

        int nodeCount = members.size();
        int columnCount = Math.max(1, (int) Math.round(Math.sqrt(nodeCount / SUMMARY_ROWS_PER_COLUMN_WIDTH)));
        int rowsPerColumn = (int) Math.ceil(nodeCount / (double) columnCount);

        PersistenceElement.writeAsciiLine(os, "    graph [labelloc=t,fontsize=20,nodesep=0.3,label=\""
                + escapeDotString(group.header.getName() + " - " + nodeCount
                        + " nodes (more than " + MAX_PRACTICAL_GRAPH_SIZE + "): graph not drawn")
                + "\"];");
        PersistenceElement.writeAsciiLine(os, "    node [shape=plain];");
        PersistenceElement.writeAsciiLine(os, "    { rank=same;");

        for (int column = 0; column < columnCount; column++) {
            int start = column * rowsPerColumn;
            int end = Math.min(start + rowsPerColumn, nodeCount);
            if (start >= end) {
                break;
            }
            StringBuilder label = new StringBuilder();
            label.append("<<TABLE BORDER=\"2\" CELLBORDER=\"0\" CELLSPACING=\"0\" CELLPADDING=\"2\" COLOR=")
                    .append(DotColorPalette.OUTLINE)
                    .append(" BGCOLOR=")
                    .append(DotColorPalette.GROUP_CLUSTER_FILL)
                    .append('>');
            for (int j = start; j < end; j++) {
                SoftwarePackageNode node = members.get(j);
                node.setGroup(true);
                label.append("<TR><TD ALIGN=\"LEFT\" BGCOLOR=")
                        .append(nodeFillColor(node))
                        .append("><FONT POINT-SIZE=\"10\">")
                        .append(escapeHtmlLabelText(node.getName()))
                        .append("</FONT></TD></TR>");
            }
            label.append("</TABLE>>");
            PersistenceElement.writeAsciiLine(os, "        \"_column_" + column + "\" [label=" + label + "];");
        }

        PersistenceElement.writeAsciiLine(os, "    }");
    }

    private static String escapeDotString(String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String escapeHtmlLabelText(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    public void exportDot(String filename, ArrayList<SoftwarePackageGroup> groups) {
        exportDot(filename, groups, -1);
    }

    private static boolean isTooLargeToDraw(SoftwarePackageGroup group) {
        return group.list.size() > MAX_PRACTICAL_GRAPH_SIZE;
    }

    private boolean namesAreGroupsAndFirstGreater(String a, String b) {
        if (!a.startsWith("_[") || !b.startsWith("_[")) {
            return false;
        }

        StringTokenizer parser1 = new StringTokenizer(a, "[]_");
        StringTokenizer parser2 = new StringTokenizer(b, "[]_");
        int na = Integer.parseInt(parser1.nextToken());
        int nb = Integer.parseInt(parser2.nextToken());
        return na < nb;
    }

    private void exportDot(String filename, ArrayList<SoftwarePackageGroup> groups, int id) {
        try {
            FileOutputStream fos = new FileOutputStream(new File(filename));

            PersistenceElement.writeAsciiLine(fos, "digraph G {");
            PersistenceElement.writeAsciiLine(fos, "    //= NODES ==============================================================");

            ungroupAllNodes();

            if (id == -1) {
                for (int i = 0; i < groups.size(); i++) {
                    exportDotNodes(fos, groups.get(i), i);
                }
            } else if (isTooLargeToDraw(groups.get(id))) {
                exportDotColumnsSummary(fos, groups.get(id));
                PersistenceElement.writeAsciiLine(fos, "}");
                fos.close();
                return;
            } else {
                exportDotNodes(fos, groups.get(id), id);
            }

            if (id == -1) {
                System.out.print("Exporting nodes not in groups...");
                for (SoftwarePackageNode node : nodes) {
                    if (!node.getGroup() && !node.getName().startsWith("[") && !node.getName().startsWith("_[")) {
                        exportDotNode(fos, node, false);
                    }
                }
                System.out.println(" Ok!");
            }

            PersistenceElement.writeAsciiLine(fos, "\n    //= ARCS ===============================================================");

            for (PackageEdge edge : graph.edges()) {
                SoftwarePackageNode aNode = edge.from();
                SoftwarePackageNode bNode = edge.to();
                String a = aNode.getName();
                String b = bNode.getName();

                String attributes = namesAreGroupsAndFirstGreater(a, b)
                        ? " [color=" + DotColorPalette.BACKWARD_GROUP_EDGE + "]"
                        : "";
                String r = "    \"" + a + "\" -> \"" + b + "\"" + attributes + ";";

                if ((id == -1) || groups.get(id).contains(bNode)) {
                    PersistenceElement.writeAsciiLine(fos, r);
                }
            }

            PersistenceElement.writeAsciiLine(fos, "}");
            fos.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void exportGroups(ArrayList<SoftwarePackageGroup> groups) {
        try {
            ensureOutputDirectory("./output/txt");
            ungroupAllNodes();
            for (SoftwarePackageGroup group : groups) {
                SoftwarePackageNode parent = group.header;
                if (parent == null || searchNodeByName(parent.getName()) == null) {
                    continue;
                }
                if (graph.outDegreeOf(parent) == 0) {
                    continue;
                }

                parent.setGroup(true);
                String filename = "./output/txt/" + normalizeFilename(group.header.getName()) + ".txt";
                FileOutputStream fos = new FileOutputStream(new File(filename));
                BufferedOutputStream bos = new BufferedOutputStream(fos);

                PersistenceElement.writeAsciiLine(bos, parent.getName());
                PersistenceElement.writeAsciiLine(bos, "#- Top packages ------------------------------------------------------------");

                for (SoftwarePackageNode n : graph.outgoingOf(parent)) {
                    n.setGroup(true);
                    PersistenceElement.writeAsciiLine(bos, n.getName());
                }

                PersistenceElement.writeAsciiLine(bos, "#- Dependent packages ------------------------------------------------------");
                for (SoftwarePackageNode n : group.list) {
                    if (!n.getGroup()) {
                        PersistenceElement.writeAsciiLine(bos, n.getName());
                    }
                }

                bos.close();
                fos.close();
            }
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(9);
        }
    }

    public void exportCleanScripts(ArrayList<SoftwarePackageGroup> groups) {
        try {
            ensureOutputDirectory("./output/cleansh");
            ungroupAllNodes();
            for (SoftwarePackageGroup group : groups) {
                SoftwarePackageNode parent = group.header;
                if (parent == null || searchNodeByName(parent.getName()) == null) {
                    continue;
                }
                if (graph.outDegreeOf(parent) == 0) {
                    continue;
                }

                parent.setGroup(true);
                String filename = "./output/cleansh/" + normalizeFilename(group.header.getName()) + ".sh";
                FileOutputStream fos = new FileOutputStream(new File(filename));
                BufferedOutputStream bos = new BufferedOutputStream(fos);

                PersistenceElement.writeAsciiLine(bos, "# " + parent.getName());
                StringBuilder command = new StringBuilder("apt-get purge ");

                for (SoftwarePackageNode n : graph.outgoingOf(parent)) {
                    n.setGroup(true);
                    command.append(n.getName()).append(' ');
                }
                for (SoftwarePackageNode n : group.list) {
                    if (!n.getGroup()) {
                        command.append(n.getName()).append(' ');
                    }
                }
                PersistenceElement.writeAsciiLine(bos, command.toString());

                bos.close();
                fos.close();
            }
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(9);
        }
    }

    public void exportTopNodesPerGroups(ArrayList<SoftwarePackageGroup> groups) {
        try {
            ensureOutputDirectory("./output/tops");
            ungroupAllNodes();
            for (SoftwarePackageGroup group : groups) {
                SoftwarePackageNode parent = group.header;
                if (parent == null || searchNodeByName(parent.getName()) == null) {
                    continue;
                }
                if (graph.outDegreeOf(parent) == 0) {
                    continue;
                }

                parent.setGroup(true);
                String filename = "./output/tops/" + normalizeFilename(group.header.getName()) + ".sh";
                FileOutputStream fos = new FileOutputStream(new File(filename));
                BufferedOutputStream bos = new BufferedOutputStream(fos);

                PersistenceElement.writeAsciiLine(bos, "# " + parent.getName());

                StringBuilder command = new StringBuilder("apt-get install ");
                int count = 0;

                for (SoftwarePackageNode n : graph.outgoingOf(parent)) {
                    n.setGroup(true);
                    if (n.getBoldName()) {
                        command.append(n.getName()).append(' ');
                        count++;
                    }
                }
                for (SoftwarePackageNode n : group.list) {
                    if (!n.getGroup() && n.getBoldName()) {
                        command.append(n.getName()).append(' ');
                        count++;
                    }
                }

                if (count == 0) {
                    PersistenceElement.writeAsciiLine(bos, "# no top nodes");
                } else {
                    PersistenceElement.writeAsciiLine(bos, command.toString());
                }

                bos.close();
                fos.close();

                if (count == 0) {
                    Files.delete(Paths.get(filename));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(9);
        }
    }

    public void exportInstallScripts(ArrayList<SoftwarePackageGroup> groups) {
        try {
            ensureOutputDirectory("./output/installsh");
            ungroupAllNodes();
            for (SoftwarePackageGroup group : groups) {
                SoftwarePackageNode parent = group.header;
                if (parent == null || searchNodeByName(parent.getName()) == null) {
                    continue;
                }
                if (graph.outDegreeOf(parent) == 0) {
                    continue;
                }

                parent.setGroup(true);
                String filename = "./output/installsh/" + normalizeFilename(group.header.getName()) + ".sh";
                FileOutputStream fos = new FileOutputStream(new File(filename));
                BufferedOutputStream bos = new BufferedOutputStream(fos);

                PersistenceElement.writeAsciiLine(bos, "# " + parent.getName());
                StringBuilder command = new StringBuilder("apt-get install ");

                for (SoftwarePackageNode n : graph.outgoingOf(parent)) {
                    n.setGroup(true);
                    command.append(n.getName()).append(' ');
                }
                PersistenceElement.writeAsciiLine(bos, command.toString());

                bos.close();
                fos.close();
            }
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(9);
        }
    }

    public void exportDotByGroups(ArrayList<SoftwarePackageGroup> groups, OutputFormats outputFormat) {
        int N = 24;
        ArrayList<ArrayList<String[]>> egroups = new ArrayList<>();
        String graphvizType = outputFormat == OutputFormats.SVG ? "svg" : "png";
        String outputDir = "./output/" + graphvizType;
        String dotDir = "./output/dot";

        try {
            Files.createDirectories(Paths.get(outputDir));
            Files.createDirectories(Paths.get(dotDir));
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(9);
        }

        for (int i = 0; i < N; i++) {
            egroups.add(new ArrayList<>());
        }

        for (int i = 0; i < groups.size(); i++) {
            System.out.print(".");
            String filename = "./output/dot/" + normalizeFilename(normalizeFilename(groups.get(i).header.getName())) + ".dot";

            SoftwarePackageNode parent = groups.get(i).header;
            if (parent == null) {
                continue;
            }
            boolean isStructureGroup = "[STRUCTURE]".equals(parent.getName());
            if (!isStructureGroup && searchNodeByName(parent.getName()) == null) {
                continue;
            }
            if (!isStructureGroup && graph.outDegreeOf(parent) == 0) {
                continue;
            }

            exportDot(filename, groups, i);
            String[] args = new String[] {
                "/usr/bin/dot",
                "-Gnodesep=0",
                "-T" + graphvizType,
                filename,
                "-o",
                outputDir + "/" + normalizeFilename(groups.get(i).header.getName()) + "." + graphvizType
            };
            egroups.get(i % N).add(args);
        }

        Thread[] ts = new Thread[N];
        for (int i = 0; i < N; i++) {
            DotWriter unit = new DotWriter(egroups.get(i));
            ts[i] = new Thread(unit);
            ts[i].start();
        }

        for (int i = 0; i < N; i++) {
            try {
                ts[i].join();
            } catch (Exception ignored) {
            }
        }
    }

    private void ungroupAllNodes() {
        for (SoftwarePackageNode node : nodes) {
            node.setGroup(false);
        }
    }

    /**
     * Deletes the files left in the per-group output folders by a previous generation.
     * The exporters skip groups that have no nodes in the current graph, so without this
     * step their old files (possibly from another project) would stay in output/.
     */
    public void clearPerGroupOutputDirectories() {
        for (String directory : PER_GROUP_OUTPUT_DIRECTORIES) {
            Path directoryPath = Path.of("output", directory);
            if (!Files.isDirectory(directoryPath)) {
                continue;
            }
            try (var entries = Files.list(directoryPath)) {
                for (Path entry : (Iterable<Path>) entries::iterator) {
                    if (Files.isRegularFile(entry)) {
                        Files.delete(entry);
                    }
                }
            } catch (IOException e) {
                throw new IllegalStateException("Could not clear output directory: " + directoryPath, e);
            }
        }
    }

    private void ensureOutputDirectory(String directory) {
        try {
            Files.createDirectories(Paths.get(directory));
        } catch (Exception e) {
            throw new IllegalStateException("Could not create output directory: " + directory, e);
        }
    }

    public void removeTransitiveArcs() {
        System.out.print("Removing transitive arcs for " + nodes.size() + " nodes: ");

        List<PackageEdge> edges = new ArrayList<>(graph.edges());
        int checked = 0;

        for (PackageEdge edge : edges) {
            SoftwarePackageNode source = edge.from();
            SoftwarePackageNode target = edge.to();

            removeDependency(source, target);
            boolean hasAlternatePath = graph.hasPath(source, target);
            if (!hasAlternatePath) {
                addDependency(source, target);
            }

            checked++;
            if (checked > 1 && (checked % 200 == 0)) {
                System.out.print(".");
            }
        }

        System.out.println(" Ok!");
    }

    void anotateGroupNodeByName(String pattern) {
        String name = "_" + pattern;

        for (SoftwarePackageNode node : nodes) {
            if (node.getName().equals(name)) {
                node.setMark(true);
                node.setSource(true);
                return;
            }
        }
    }

    public void anotateGroups() {
        for (SoftwarePackageNode node : nodes) {
            if (node.getName().startsWith("[") && node.getMark()) {
                anotateGroupNodeByName(node.getName());
            }
        }
    }

    public void inundarV2(SoftwarePackageNode n) {
        ArrayDeque<SoftwarePackageNode> pending = new ArrayDeque<>();
        pending.push(n);

        while (!pending.isEmpty()) {
            SoftwarePackageNode current = pending.pop();
            if (current.getMark()) {
                continue;
            }
            current.setSource(true);
            current.setMark(true);

            for (SoftwarePackageNode next : graph.outgoingOf(current)) {
                pending.push(next);
            }
        }
    }

    public void inundarV3(SoftwarePackageNode n) {
        ArrayDeque<SoftwarePackageNode> pending = new ArrayDeque<>();
        pending.push(n);

        while (!pending.isEmpty()) {
            SoftwarePackageNode current = pending.pop();
            if (current.getMark()) {
                continue;
            }
            current.setSource(true);
            current.setMark(true);

            for (SoftwarePackageNode previous : graph.incomingOf(current)) {
                pending.push(previous);
            }
        }
    }

    public void initNodesAnotation() {
        for (SoftwarePackageNode node : nodes) {
            node.setSource(false);
            node.setSink(false);
            node.setMark(false);
        }
    }

    public void anotateSingleNode(String seed) {
        SoftwarePackageNode n = searchNodeByName(seed);
        if (n == null) {
            return;
        }
        n.setMark(true);
        n.setSource(true);
    }

    public void markPackageAndItsDependencies(String seed) {
        SoftwarePackageNode n = searchNodeByName(seed);
        if (n == null) {
            return;
        }
        n.setMark(true);
        n.setSource(true);
        n.setBoldName(true);

        for (SoftwarePackageNode child : graph.outgoingOf(n)) {
            inundarV2(child);
        }
    }

    public void markPackageAndItsClients(String seed) {
        SoftwarePackageNode n = searchNodeByName(seed);
        if (n == null) {
            return;
        }
        n.setMark(true);
        n.setSource(true);

        for (SoftwarePackageNode parent : graph.incomingOf(n)) {
            inundarV3(parent);
        }
    }

    public void anotateNodes(ArrayList<SoftwarePackageGroup> groups) {
        System.out.print("Anotating nodes... ");

        for (SoftwarePackageNode node : nodes) {
            node.setSource(graph.inDegreeOf(node) == 0);
            node.setSink(graph.outDegreeOf(node) == 0);
        }

        for (SoftwarePackageGroup group : groups) {
            SoftwarePackageNode header = group.header;
            for (SoftwarePackageNode n : graph.outgoingOf(header)) {
                n.setSource(true);
            }
        }

        System.out.println(" Ok!");
    }

    public void save(String filename) {
        try {
            FileOutputStream fos = new FileOutputStream(new File(filename));

            for (SoftwarePackageNode node : nodes) {
                String line = "n " + node.getName() + (node.getIsBad() ? " bad" : " good");
                PersistenceElement.writeAsciiLine(fos, line);
            }

            for (PackageEdge edge : graph.edges()) {
                SoftwarePackageNode source = edge.from();
                SoftwarePackageNode target = edge.to();
                String line = "r " + source.getName() + " " + target.getName();
                PersistenceElement.writeAsciiLine(fos, line);
            }

            fos.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private boolean isOnList(ArrayList<SoftwarePackageNode> list, SoftwarePackageNode subject) {
        for (SoftwarePackageNode node : list) {
            if (node == subject) {
                return true;
            }
        }
        return false;
    }

    public void cleangroup(ArrayList<SoftwarePackageNode> list, SoftwarePackageNode groupParent) {
        Set<SoftwarePackageNode> groupSet = new HashSet<>(list);

        for (SoftwarePackageNode n : nodes) {
            if (groupParent.getName().equals(n.getName()) || groupSet.contains(n) || n.getParentGroupNode() == null) {
                continue;
            }

            List<SoftwarePackageNode> toRemove = new ArrayList<>();
            for (SoftwarePackageNode child : graph.outgoingOf(n)) {
                if (groupSet.contains(child)) {
                    toRemove.add(child);
                    if (n.getParentGroupNode() != null) {
                        appendCleanRelationsGraphLine(n.getParentGroupNode().getName() + "." + n.getName() + " -> " + groupParent.getName() + "." + child.getName());
                        n.getParentGroupNode().addExternalGroupDependency(groupParent);
                    }
                }
            }

            for (SoftwarePackageNode child : toRemove) {
                removeDependency(n, child);
            }
        }
    }

    private void addGroupDependency(SoftwarePackageNode from, SoftwarePackageNode to) {
        String fromName = "_" + from.getName();
        String toName = "_" + to.getName();
        SoftwarePackageNode a = searchNodeByName(fromName);
        SoftwarePackageNode b = searchNodeByName(toName);
        if (a != null && b != null) {
            addDependency(a, b);
        } else {
            appendCleanRelationsGraphLine("ERROR: broken links");
        }
    }

    private void appendCleanRelationsGraphLine(String line) {
        try {
            Files.createDirectories(CLEAN_RELATIONS_GRAPH_PATH.getParent());
            Files.writeString(
                    CLEAN_RELATIONS_GRAPH_PATH,
                    line + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // Keep graph processing resilient even if logging file cannot be written.
        }
    }

    public void addGroupNodes(ArrayList<SoftwarePackageGroup> groups) {
        SoftwarePackageGroup ng = new SoftwarePackageGroup("[STRUCTURE]");
        singleGroupStructure = groups.size() == 1;

        for (SoftwarePackageGroup group : groups) {
            SoftwarePackageNode n = addNode("_" + group.header.getName());
            ng.list.add(n);
        }

        for (SoftwarePackageGroup group : groups) {
            SoftwarePackageNode n = group.header;
            for (SoftwarePackageNode dependency : n.getExternalGroupDependencies()) {
                addGroupDependency(n, dependency);
            }
        }

        groups.add(ng);
    }

    public void reportNodesOutsideGroups() {
        for (SoftwarePackageNode n : nodes) {
            if (n.getParentGroupNode() == null && !n.getName().startsWith("[")) {
                System.out.println("  - Orphaned node: " + n.getName());
            }
        }
    }
}
