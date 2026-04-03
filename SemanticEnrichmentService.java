// ==========================
// FILE: SemanticEnrichmentService.java
// ==========================

import java.util.*;
import java.util.concurrent.*;

/**
 * SemanticEnrichmentService
 *
 * Responsibilities:
 * - Enhance chunks using LLM (or pluggable AI service)
 * - Generate summaries, intents, semantic tags, questions
 * - Apply selective enrichment (not all chunks)
 *
 * Design:
 * - Decoupled from chunking
 * - Batch-friendly
 * - Cache-ready
 * - Fail-safe (graceful degradation)
 */
public class SemanticEnrichmentService {

    // ==========================
    // CONFIGURATION
    // ==========================

    private static final int MAX_BATCH_SIZE = 20;

    // Example: plug your real LLM client here
    private LLMClient llmClient = new LLMClient();

    // ==========================
    // ENTRY POINT
    // ==========================

    public List<CodeChunk> enrichChunks(List<CodeChunk> chunks) {

        List<CodeChunk> result = new ArrayList<>();

        List<CodeChunk> batch = new ArrayList<>();

        for (CodeChunk chunk : chunks) {

            if (shouldEnrich(chunk)) {
                batch.add(chunk);

                if (batch.size() >= MAX_BATCH_SIZE) {
                    result.addAll(processBatch(batch));
                    batch.clear();
                }
            } else {
                result.add(chunk); // skip enrichment
            }
        }

        if (!batch.isEmpty()) {
            result.addAll(processBatch(batch));
        }

        return result;
    }

    // ==========================
    // FILTERING LOGIC
    // ==========================

    /**
     * Decide whether to call LLM for this chunk
     */
    private boolean shouldEnrich(CodeChunk chunk) {

        String layer = (String) chunk.metadata.get("layer");
        Integer size = (Integer) chunk.metadata.get("token_size");

        // High-value targets
        if ("controller".equals(layer)) return true;
        if ("service".equals(layer)) return true;

        // Large chunks benefit more
        if (size != null && size > 200) return true;

        return false;
    }

    // ==========================
    // BATCH PROCESSING
    // ==========================

    private List<CodeChunk> processBatch(List<CodeChunk> batch) {

        List<CodeChunk> enriched = new ArrayList<>();

        for (CodeChunk chunk : batch) {
            try {
                enriched.add(enrichSingle(chunk));
            } catch (Exception e) {
                // Fail-safe: fallback to original chunk
                enriched.add(chunk);
            }
        }

        return enriched;
    }

    // ==========================
    // SINGLE CHUNK ENRICHMENT
    // ==========================

    private CodeChunk enrichSingle(CodeChunk chunk) {

        String content = chunk.content;

        // ---- LLM CALL ----
        LLMResponse response = llmClient.enrich(content);

        // ---- APPLY ENRICHMENT ----
        if (response != null) {

            if (response.summary != null) {
                chunk.metadata.put("llm_summary", response.summary);
            }

            if (response.intent != null) {
                chunk.metadata.put("llm_intent", response.intent);
            }

            if (response.keywords != null) {
                chunk.metadata.put("llm_keywords", response.keywords);
            }

            if (response.questions != null) {
                chunk.metadata.put("llm_questions", response.questions);
            }
        }

        return chunk;
    }

    // ==========================
    // LLM CLIENT (PLUGGABLE)
    // ==========================

    /**
     * Replace this with:
     * - Azure OpenAI
     * - AWS Bedrock (Titan)
     * - OpenAI API
     * - Local model
     */
    static class LLMClient {

        public LLMResponse enrich(String content) {

            // ---- PROMPT DESIGN ----
            String prompt = buildPrompt(content);

            // ---- MOCK RESPONSE (replace with real API call) ----
            return mockResponse(content);

            // Real implementation example:
            // return callAzureOpenAI(prompt);
        }

        private String buildPrompt(String content) {
            return """
            Analyze the following code and provide:
            1. Short summary
            2. Intent (data-access, api-layer, business-logic, validation, etc.)
            3. Keywords
            4. Possible developer questions

            Code:
            """ + content;
        }

        // ==========================
        // MOCK (REPLACE IN PROD)
        // ==========================

        private LLMResponse mockResponse(String content) {

            LLMResponse r = new LLMResponse();

            if (content.contains("findById")) {
                r.summary = "Fetches entity from database using ID";
                r.intent = "data-access";
                r.keywords = List.of("fetch", "repository", "id");
                r.questions = List.of("How is entity fetched?", "Where is repository used?");
            } else {
                r.summary = "Handles business logic";
                r.intent = "business-logic";
                r.keywords = List.of("logic", "processing");
                r.questions = List.of("What does this method do?");
            }

            return r;
        }
    }

    // ==========================
    // RESPONSE MODEL
    // ==========================

    static class LLMResponse {
        String summary;
        String intent;
        List<String> keywords;
        List<String> questions;
    }
}
