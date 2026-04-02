import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.yaml.snakeyaml.Yaml;
import org.w3c.dom.*;
import javax.xml.parsers.*;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Master orchestrator for ingestion pipeline.
 * Handles ALL file types with best-practice parsing strategies.
 */
public class IngestionOrchestrator {

    private ParserLayer parserLayer = new ParserLayer();
    private ChunkingEngine chunkingEngine = new ChunkingEngine();

    private ObjectMapper objectMapper = new ObjectMapper();
    private Yaml yamlParser = new Yaml();

    /**
     * Entry point: process entire project directory
     */
    public List<CodeChunk> processProject(String rootPath) throws IOException {
        List<CodeChunk> allChunks = new ArrayList<>();

        Files.walk(Paths.get(rootPath))
                .filter(Files::isRegularFile)
                .forEach(path -> {
                    try {
                        allChunks.addAll(routeFile(path));
                    } catch (Exception e) {
                        System.err.println("Error processing file: " + path);
                        e.printStackTrace();
                    }
                });

        // Final step before embedding
        return chunkingEngine.refineChunks(allChunks);
    }

    /**
     * Route file to appropriate parser
     */
    private List<CodeChunk> routeFile(Path path) throws Exception {
        String file = path.toString().toLowerCase();

        if (file.endsWith(".java")) {
            return parserLayer.parseFile(path);
        }

        if (file.endsWith(".json")) {
            return processJson(path);
        }

        if (file.endsWith(".yaml") || file.endsWith(".yml")) {
            return processYaml(path);
        }

        if (file.endsWith(".xml")) {
            return processXml(path);
        }

        if (file.endsWith(".properties") || file.endsWith(".env")) {
            return processProperties(path);
        }

        if (file.endsWith(".md")) {
            return processMarkdown(path);
        }

        if (file.contains("dockerfile")) {
            return processDockerfile(path);
        }

        if (file.endsWith(".gradle") || file.endsWith("pom.xml")) {
            return processBuildFile(path);
        }

        if (file.endsWith(".sh") || file.endsWith(".bat")) {
            return processScript(path);
        }

        return processPlainText(path);
    }

    // ==========================
    // JSON PROCESSING (STRUCTURED TREE)
    // ==========================

    private List<CodeChunk> processJson(Path path) throws IOException {
        JsonNode root = objectMapper.readTree(path.toFile());
        List<CodeChunk> chunks = new ArrayList<>();

        traverseJson(root, "", path, chunks);

        return chunks;
    }

    /**
     * Recursively traverse JSON tree → create chunks per logical object
     */
    private void traverseJson(JsonNode node, String prefix, Path path, List<CodeChunk> chunks) {
        if (node.isObject()) {
            ObjectNode obj = (ObjectNode) node;

            CodeChunk chunk = new CodeChunk();
            chunk.content = obj.toPrettyString();

            chunk.metadata.put("file", path.toString());
            chunk.metadata.put("type", "json");
            chunk.metadata.put("path", prefix);

            chunks.add(chunk);

            obj.fieldNames().forEachRemaining(field -> {
                traverseJson(obj.get(field), prefix + "." + field, path, chunks);
            });
        }
    }

    // ==========================
    // YAML PROCESSING (KEY GROUPING)
    // ==========================

    private List<CodeChunk> processYaml(Path path) throws IOException {
        String content = Files.readString(path);
        Map<String, Object> yaml = yamlParser.load(content);

        List<CodeChunk> chunks = new ArrayList<>();

        for (Map.Entry<String, Object> entry : yaml.entrySet()) {
            CodeChunk chunk = new CodeChunk();
            chunk.content = entry.getKey() + ": " + entry.getValue();

            chunk.metadata.put("file", path.toString());
            chunk.metadata.put("type", "yaml");
            chunk.metadata.put("key", entry.getKey());

            chunks.add(chunk);
        }

        return chunks;
    }

    // ==========================
    // XML PROCESSING (NODE-LEVEL)
    // ==========================

    private List<CodeChunk> processXml(Path path) throws Exception {
        List<CodeChunk> chunks = new ArrayList<>();

        DocumentBuilder builder = DocumentBuilderFactory.newInstance().newDocumentBuilder();
        Document doc = builder.parse(path.toFile());

        NodeList nodes = doc.getElementsByTagName("*");

        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);

            CodeChunk chunk = new CodeChunk();
            chunk.content = nodeToString(node);

            chunk.metadata.put("file", path.toString());
            chunk.metadata.put("type", "xml");
            chunk.metadata.put("tag", node.getNodeName());

            chunks.add(chunk);
        }

        return chunks;
    }

    private String nodeToString(Node node) {
        return "<" + node.getNodeName() + ">" + node.getTextContent() + "</" + node.getNodeName() + ">";
    }

    // ==========================
    // PROPERTIES / ENV FILES
    // ==========================

    private List<CodeChunk> processProperties(Path path) throws IOException {
        Properties props = new Properties();
        props.load(new FileInputStream(path.toFile()));

        List<CodeChunk> chunks = new ArrayList<>();

        for (String key : props.stringPropertyNames()) {
            CodeChunk chunk = new CodeChunk();
            chunk.content = key + "=" + props.getProperty(key);

            chunk.metadata.put("file", path.toString());
            chunk.metadata.put("type", "config");
            chunk.metadata.put("key", key);

            chunks.add(chunk);
        }

        return chunks;
    }

    // ==========================
    // MARKDOWN (HEADING-BASED)
    // ==========================

    private List<CodeChunk> processMarkdown(Path path) throws IOException {
        List<CodeChunk> chunks = new ArrayList<>();
        List<String> lines = Files.readAllLines(path);

        StringBuilder buffer = new StringBuilder();
        String currentHeader = "root";

        for (String line : lines) {
            if (line.startsWith("#")) {
                if (buffer.length() > 0) {
                    chunks.add(createMarkdownChunk(buffer.toString(), currentHeader, path));
                    buffer = new StringBuilder();
                }
                currentHeader = line;
            }
            buffer.append(line).append("\n");
        }

        if (buffer.length() > 0) {
            chunks.add(createMarkdownChunk(buffer.toString(), currentHeader, path));
        }

        return chunks;
    }

    private CodeChunk createMarkdownChunk(String content, String header, Path path) {
        CodeChunk chunk = new CodeChunk();
        chunk.content = content;

        chunk.metadata.put("file", path.toString());
        chunk.metadata.put("type", "markdown");
        chunk.metadata.put("section", header);

        return chunk;
    }

    // ==========================
    // DOCKERFILE
    // ==========================

    private List<CodeChunk> processDockerfile(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path);
        List<CodeChunk> chunks = new ArrayList<>();

        for (String line : lines) {
            if (line.trim().isEmpty()) continue;

            CodeChunk chunk = new CodeChunk();
            chunk.content = line;

            chunk.metadata.put("file", path.toString());
            chunk.metadata.put("type", "docker");
            chunk.metadata.put("instruction", line.split(" ")[0]);

            chunks.add(chunk);
        }

        return chunks;
    }

    // ==========================
    // BUILD FILES (MAVEN / GRADLE)
    // ==========================

    private List<CodeChunk> processBuildFile(Path path) throws IOException {
        String content = Files.readString(path);

        List<CodeChunk> chunks = new ArrayList<>();

        // Simple dependency extraction
        String[] parts = content.split("dependencies");

        int seq = 1;
        for (String part : parts) {
            CodeChunk chunk = new CodeChunk();
            chunk.content = part;

            chunk.metadata.put("file", path.toString());
            chunk.metadata.put("type", "build");
            chunk.metadata.put("sequence", seq++);

            chunks.add(chunk);
        }

        return chunks;
    }

    // ==========================
    // SCRIPTS (LINE + BLOCK)
    // ==========================

    private List<CodeChunk> processScript(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path);
        List<CodeChunk> chunks = new ArrayList<>();

        StringBuilder buffer = new StringBuilder();

        for (String line : lines) {
            if (line.startsWith("#")) continue; // skip comments

            buffer.append(line).append("\n");

            if (line.endsWith(";") || line.isEmpty()) {
                CodeChunk chunk = new CodeChunk();
                chunk.content = buffer.toString();

                chunk.metadata.put("file", path.toString());
                chunk.metadata.put("type", "script");

                chunks.add(chunk);
                buffer = new StringBuilder();
            }
        }

        return chunks;
    }

    // ==========================
    // FALLBACK (PLAIN TEXT)
    // ==========================

    private List<CodeChunk> processPlainText(Path path) throws IOException {
        String content = Files.readString(path);

        List<CodeChunk> chunks = new ArrayList<>();

        String[] parts = content.split("\\n\\n");

        int seq = 1;
        for (String part : parts) {
            CodeChunk chunk = new CodeChunk();
            chunk.content = part;

            chunk.metadata.put("file", path.toString());
            chunk.metadata.put("type", "text");
            chunk.metadata.put("sequence", seq++);

            chunks.add(chunk);
        }

        return chunks;
    }
}
