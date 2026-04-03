// ==========================
// FILE: ParserLayer.java (COMPREHENSIVE)
// ==========================

import com.github.javaparser.*;
import com.github.javaparser.ast.*;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.type.*;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * ParserLayer
 *
 * Responsibilities:
 * - Traverse Java project
 * - Parse Java files using AST (JavaParser)
 * - Extract method-level chunks
 * - Build meaningful metadata for RAG retrieval
 *
 * Design Principles:
 * - Method = primary unit of chunking
 * - Metadata = minimal but high-signal
 * - Avoid full AST dump (too noisy)
 */

class CodeChunk {
    public String content;
    public Map<String, Object> metadata = new HashMap<>();
}

public class ParserLayer {

    private final JavaParser parser;

    public ParserLayer() {
        this.parser = new JavaParser();
    }

    // ==========================
    // ENTRY: PARSE PROJECT
    // ==========================

    /**
     * Walk entire directory and parse all Java files
     */
    public List<CodeChunk> parseProject(String rootPath) throws IOException {
        List<CodeChunk> chunks = new ArrayList<>();

        Files.walk(Paths.get(rootPath))
                .filter(path -> path.toString().endsWith(".java"))
                .forEach(path -> {
                    try {
                        chunks.addAll(parseFile(path));
                    } catch (Exception e) {
                        System.err.println("Error parsing: " + path);
                        e.printStackTrace();
                    }
                });

        return chunks;
    }

    // ==========================
    // PARSE SINGLE FILE
    // ==========================

    public List<CodeChunk> parseFile(Path filePath) throws IOException {
        List<CodeChunk> chunks = new ArrayList<>();

        ParseResult<CompilationUnit> result = parser.parse(filePath);

        if (result.getResult().isEmpty()) {
            return chunks;
        }

        CompilationUnit cu = result.getResult().get();

        String packageName = cu.getPackageDeclaration()
                .map(p -> p.getNameAsString())
                .orElse("default");

        // Process all classes/interfaces
        cu.findAll(ClassOrInterfaceDeclaration.class)
                .forEach(cls -> chunks.addAll(processClass(cls, filePath, packageName)));

        return chunks;
    }

    // ==========================
    // CLASS PROCESSING
    // ==========================

    private List<CodeChunk> processClass(ClassOrInterfaceDeclaration cls,
                                         Path filePath,
                                         String packageName) {

        List<CodeChunk> chunks = new ArrayList<>();

        String className = cls.getNameAsString();

        // Extract class-level annotations
        List<String> classAnnotations = extractAnnotations(cls);

        // Extract class fields
        Set<String> classFields = extractClassFields(cls);

        // Process each method
        for (MethodDeclaration method : cls.getMethods()) {
            CodeChunk chunk = processMethod(method, filePath, packageName, className, classAnnotations, classFields);
            chunks.add(chunk);
        }

        return chunks;
    }

    // ==========================
    // METHOD PROCESSING
    // ==========================

    private CodeChunk processMethod(MethodDeclaration method,
                                    Path filePath,
                                    String packageName,
                                    String className,
                                    List<String> classAnnotations,
                                    Set<String> classFields) {

        CodeChunk chunk = new CodeChunk();

        // -------- CONTENT --------
        chunk.content = method.toString();

        Map<String, Object> meta = chunk.metadata;

        // -------- BASIC IDENTITY --------
        meta.put("file", filePath.toString());
        meta.put("package", packageName);
        meta.put("class", className);
        meta.put("method", method.getNameAsString());

        // -------- SIGNATURE --------
        meta.put("returns", method.getType().asString());
        meta.put("modifiers", method.getModifiers().toString());

        // -------- PARAMETERS --------
        List<String> params = new ArrayList<>();
        method.getParameters().forEach(p -> {
            params.add(p.getType().asString() + " " + p.getNameAsString());
        });
        meta.put("parameters", params);

        // -------- ANNOTATIONS --------
        List<String> annotations = new ArrayList<>(classAnnotations);
        annotations.addAll(extractAnnotations(method));
        meta.put("annotations", annotations);

        // -------- RELATIONSHIPS --------
        meta.put("dependencies", extractDependencies(method));
        meta.put("calls", extractMethodCalls(method));
        meta.put("fields_used", extractFieldUsage(method, classFields));

        // -------- SPRING LAYER --------
        meta.put("layer", detectLayer(annotations));

        return chunk;
    }

    // ==========================
    // EXTRACTION HELPERS
    // ==========================

    private Set<String> extractClassFields(ClassOrInterfaceDeclaration cls) {
        Set<String> fields = new HashSet<>();

        cls.getFields().forEach(field -> {
            field.getVariables().forEach(v -> fields.add(v.getNameAsString()));
        });

        return fields;
    }

    private List<String> extractAnnotations(NodeWithAnnotations<?> node) {
        List<String> annotations = new ArrayList<>();

        node.getAnnotations().forEach(a -> {
            annotations.add(a.getNameAsString());
        });

        return annotations;
    }

    /**
     * Extract type dependencies used inside method
     */
    private List<String> extractDependencies(MethodDeclaration method) {
        Set<String> deps = new HashSet<>();

        method.findAll(ClassOrInterfaceType.class)
                .forEach(type -> deps.add(type.getNameAsString()));

        return new ArrayList<>(deps);
    }

    /**
     * Extract method calls (with scope when available)
     */
    private List<String> extractMethodCalls(MethodDeclaration method) {
        List<String> calls = new ArrayList<>();

        method.findAll(MethodCallExpr.class).forEach(call -> {
            String callName = call.getNameAsString();

            if (call.getScope().isPresent()) {
                callName = call.getScope().get().toString() + "." + callName;
            }

            calls.add(callName);
        });

        return calls;
    }

    /**
     * Extract only class field usage (not local variables)
     */
    private List<String> extractFieldUsage(MethodDeclaration method, Set<String> classFields) {
        Set<String> usedFields = new HashSet<>();

        method.findAll(NameExpr.class).forEach(expr -> {
            String name = expr.getNameAsString();
            if (classFields.contains(name)) {
                usedFields.add(name);
            }
        });

        return new ArrayList<>(usedFields);
    }

    /**
     * Detect application layer (Spring Boot heuristic)
     */
    private String detectLayer(List<String> annotations) {
        for (String ann : annotations) {
            if (ann.equalsIgnoreCase("Service")) return "service";
            if (ann.equalsIgnoreCase("Repository")) return "repository";
            if (ann.equalsIgnoreCase("RestController") || ann.equalsIgnoreCase("Controller")) return "controller";
        }
        return "unknown";
    }
}
