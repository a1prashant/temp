// ==========================
// FILE: ChunkingEngine.java
// ==========================

import java.util.*;

/**
 * ChunkingEngine
 *
 * Responsibilities:
 * - Convert parser output into embedding-ready chunks
 * - Apply multi-stage splitting:
 *      1. Semantic (logic-aware)
 *      2. Structured (line grouping)
 *      3. Token fallback (with overlap)
 * - Maintain hierarchy (parent → child)
 * - Add lightweight deterministic enrichment
 *
 * NOTE:
 * - No LLM calls here (strictly deterministic)
 */
public class ChunkingEngine {

    // ==========================
    // CONFIGURATION
    // ==========================

    private static final int MAX_TOKENS = 500;
    private static final int MIN_TOKENS = 120;
    private static final int OVERLAP_TOKENS = 50;

    // ==========================
    // ENTRY POINT
    // ==========================

    public List<CodeChunk> process(List<CodeChunk> inputChunks) {

        List<CodeChunk> finalChunks = new ArrayList<>();

        for (CodeChunk chunk : inputChunks) {

            int size = estimateTokens(chunk.content);

            if (size > MAX_TOKENS) {
                finalChunks.addAll(splitLargeChunk(chunk));
            } else if (size < MIN_TOKENS) {
                finalChunks.add(enrichChunk(chunk)); // keep small chunks intact
            } else {
                finalChunks.add(enrichChunk(chunk));
            }
        }

        return finalChunks;
    }

    // ==========================
    // LARGE CHUNK HANDLING
    // ==========================

    private List<CodeChunk> splitLargeChunk(CodeChunk parent) {

        // 1. Try semantic splitting
        List<CodeChunk> semantic = semanticSplit(parent);
        if (!semantic.isEmpty()) return semantic;

        // 2. Try structured splitting
        List<CodeChunk> structured = structuredSplit(parent);
        if (!structured.isEmpty()) return structured;

        // 3. Fallback to token-based
        return tokenSplit(parent);
    }

    // ==========================
    // SEMANTIC SPLIT
    // ==========================

    /**
     * Splits based on logical constructs (heuristic).
     * Upgrade later to AST-based splitting.
     */
    private List<CodeChunk> semanticSplit(CodeChunk parent) {

        String content = parent.content;

        String[] blocks = content.split(
                "(?=\\bif\\s*\\(|\\bfor\\s*\\(|\\bwhile\\s*\\(|\\btry\\s*\\{|\\bswitch\\s*\\(|\\bcatch\\s*\\()"
        );

        if (blocks.length <= 1) {
            return Collections.emptyList();
        }

        List<CodeChunk> result = new ArrayList<>();
        int sequence = 1;

        for (String block : blocks) {

            int size = estimateTokens(block);

            if (size < MIN_TOKENS) continue;

            result.add(createChildChunk(block, parent, sequence++));
        }

        return result;
    }

    // ==========================
    // STRUCTURED SPLIT
    // ==========================

    /**
     * Line-based grouping respecting token limits
     */
    private List<CodeChunk> structuredSplit(CodeChunk parent) {

        String[] lines = parent.content.split("\\n");

        List<CodeChunk> result = new ArrayList<>();

        StringBuilder buffer = new StringBuilder();
        int currentSize = 0;
        int sequence = 1;

        for (String line : lines) {

            int tokens = estimateTokens(line);

            if (currentSize + tokens > MAX_TOKENS && buffer.length() > 0) {
                result.add(createChildChunk(buffer.toString(), parent, sequence++));
                buffer = new StringBuilder();
                currentSize = 0;
            }

            buffer.append(line).append("\n");
            currentSize += tokens;
        }

        if (buffer.length() > 0) {
            result.add(createChildChunk(buffer.toString(), parent, sequence));
        }

        return result;
    }

    // ==========================
    // TOKEN SPLIT (FALLBACK)
    // ==========================

    /**
     * Fixed-size chunking with overlap
     */
    private List<CodeChunk> tokenSplit(CodeChunk parent) {

        List<CodeChunk> result = new ArrayList<>();

        String content = parent.content;
        int length = content.length();

        int window = MAX_TOKENS * 4;
        int overlap = OVERLAP_TOKENS * 4;

        int start = 0;
        int sequence = 1;

        while (start < length) {

            int end = Math.min(start + window, length);

            String part = content.substring(start, end);

            result.add(createChildChunk(part, parent, sequence++));

            start = end - overlap;

            if (start < 0) start = 0;
            if (start >= length) break;
        }

        return result;
    }

    // ==========================
    // CHILD CHUNK CREATION
    // ==========================

    private CodeChunk createChildChunk(String content, CodeChunk parent, int sequence) {

        CodeChunk child = new CodeChunk();
        child.content = content;

        // inherit metadata
        child.metadata.putAll(parent.metadata);

        // hierarchy
        child.metadata.put("chunk_type", "child");
        child.metadata.put("sequence", sequence);
        child.metadata.put("parent_method", parent.metadata.get("method"));

        return enrichChunk(child);
    }

    // ==========================
    // ENRICHMENT (DETERMINISTIC)
    // ==========================

    private CodeChunk enrichChunk(CodeChunk chunk) {

        // token size
        chunk.metadata.put("token_size", estimateTokens(chunk.content));

        // summary (heuristic)
        chunk.metadata.put("summary", generateSummary(chunk.content));

        // normalized calls
        chunk.metadata.put("semantic_calls", normalizeCalls(chunk));

        // intent classification
        chunk.metadata.put("intent", detectIntent(chunk.content));

        return chunk;
    }

    // ==========================
    // SEMANTIC HELPERS
    // ==========================

    private String generateSummary(String content) {

        if (content.contains("findById")) return "Fetch entity by ID";
        if (content.contains("save")) return "Persist data";
        if (content.contains("delete")) return "Delete data";
        if (content.contains("validate")) return "Validation logic";

        return "General logic";
    }

    private List<String> normalizeCalls(CodeChunk chunk) {

        List<String> calls = (List<String>) chunk.metadata.get("calls");
        List<String> normalized = new ArrayList<>();

        if (calls == null) return normalized;

        for (String call : calls) {

            String lower = call.toLowerCase();

            if (lower.contains("find")) normalized.add("fetch data");
            else if (lower.contains("save")) normalized.add("store data");
            else if (lower.contains("delete")) normalized.add("remove data");
            else normalized.add(call);
        }

        return normalized;
    }

    private String detectIntent(String content) {

        String lower = content.toLowerCase();

        if (lower.contains("repository") || lower.contains("find"))
            return "data-access";

        if (lower.contains("controller") || lower.contains("request"))
            return "api-layer";

        if (lower.contains("service"))
            return "business-logic";

        return "general";
    }

    // ==========================
    // TOKEN ESTIMATION
    // ==========================

    /**
     * Approximate token count (replace later with tokenizer)
     */
    private int estimateTokens(String text) {
        return text.length() / 4;
    }
}
