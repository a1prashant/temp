
// ==========================
// FILE 2: ChunkingEngine.java (COMPREHENSIVE)
// ==========================

import java.util.*;

/**
 * Advanced Chunking Engine
 * - Structure-aware + semantic + fallback
 * - Parent-child linking
 * - Adaptive chunk sizing
 * - Metadata enrichment
 */
class ChunkingEngine {

    private static final int MAX_TOKENS = 500;
    private static final int MIN_TOKENS = 120;
    private static final int OVERLAP_TOKENS = 50;

    /**
     * Entry point
     */
    public List<CodeChunk> refineChunks(List<CodeChunk> inputChunks) {
        List<CodeChunk> output = new ArrayList<>();

        for (CodeChunk chunk : inputChunks) {
            int size = estimateTokens(chunk.content);

            if (size > MAX_TOKENS) {
                output.addAll(handleLargeChunk(chunk));
            } else if (size < MIN_TOKENS) {
                output.add(enrichChunk(chunk));
            } else {
                output.add(enrichChunk(chunk));
            }
        }

        return output;
    }

    // ==========================
    // LARGE CHUNK HANDLING
    // ==========================

    private List<CodeChunk> handleLargeChunk(CodeChunk chunk) {

        // Try semantic splitting first
        List<CodeChunk> semantic = semanticSplit(chunk);

        if (!semantic.isEmpty()) return semantic;

        // Fallback to structured splitting
        List<CodeChunk> structured = structuredSplit(chunk);

        if (!structured.isEmpty()) return structured;

        // Final fallback → token-based split
        return tokenSplit(chunk);
    }

    // ==========================
    // SEMANTIC SPLITTING
    // ==========================

    /**
     * Splits based on logical separators (if/try/loops etc.)
     */
    private List<CodeChunk> semanticSplit(CodeChunk chunk) {
        List<CodeChunk> result = new ArrayList<>();

        String content = chunk.content;

        String[] blocks = content.split("(?=if\s*\(|try\s*\{|for\s*\(|while\s*\()" );

        if (blocks.length <= 1) return result;

        int seq = 1;
        for (String block : blocks) {
            if (estimateTokens(block) < MIN_TOKENS) continue;

            result.add(createChildChunk(block, chunk, seq++));
        }

        return result;
    }

    // ==========================
    // STRUCTURED SPLITTING
    // ==========================

    /**
     * Splits by logical code sections (line-based grouping with awareness)
     */
    private List<CodeChunk> structuredSplit(CodeChunk chunk) {
        List<CodeChunk> result = new ArrayList<>();

        String[] lines = chunk.content.split("\n");

        StringBuilder buffer = new StringBuilder();
        int size = 0;
        int seq = 1;

        for (String line : lines) {
            int tokens = estimateTokens(line);

            if (size + tokens > MAX_TOKENS) {
                result.add(createChildChunk(buffer.toString(), chunk, seq++));
                buffer = new StringBuilder();
                size = 0;
            }

            buffer.append(line).append("
");
            size += tokens;
        }

        if (buffer.length() > 0) {
            result.add(createChildChunk(buffer.toString(), chunk, seq));
        }

        return result;
    }

    // ==========================
    // TOKEN SPLITTING (FINAL FALLBACK)
    // ==========================

    private List<CodeChunk> tokenSplit(CodeChunk chunk) {
        List<CodeChunk> result = new ArrayList<>();

        String content = chunk.content;
        int length = content.length();

        int start = 0;
        int seq = 1;

        while (start < length) {
            int end = Math.min(start + MAX_TOKENS * 4, length);

            String part = content.substring(start, end);

            result.add(createChildChunk(part, chunk, seq++));

            start = end - OVERLAP_TOKENS * 4;
            if (start < 0) start = 0;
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

        // add hierarchy info
        child.metadata.put("parent_method", parent.metadata.get("method"));
        child.metadata.put("sequence", sequence);
        child.metadata.put("chunk_type", "child");

        return enrichChunk(child);
    }

    // ==========================
    // ENRICHMENT
    // ==========================

    private CodeChunk enrichChunk(CodeChunk chunk) {

        chunk.metadata.put("token_size", estimateTokens(chunk.content));

        // Add summary
        chunk.metadata.put("summary", generateSummary(chunk.content));

        // Normalize calls
        chunk.metadata.put("semantic_calls", normalizeCalls(chunk));

        // Detect intent
        chunk.metadata.put("intent", detectIntent(chunk.content));

        return chunk;
    }

    // ==========================
    // SEMANTIC HELPERS
    // ==========================

    private String generateSummary(String content) {

        if (content.contains("findById")) return "Fetch entity by ID";
        if (content.contains("save")) return "Persist data";
        if (content.contains("delete")) return "Delete operation";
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
        content = content.toLowerCase();

        if (content.contains("repository") || content.contains("find")) return "data-access";
        if (content.contains("controller") || content.contains("request")) return "api-layer";
        if (content.contains("service")) return "business-logic";

        return "general";
    }

    // ==========================
    // TOKEN ESTIMATION
    // ==========================

    private int estimateTokens(String text) {
        return text.length() / 4; // heuristic
    }
}