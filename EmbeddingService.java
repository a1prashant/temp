// ==========================
// FILE: EmbeddingService.java
// ==========================

import java.util.*;
import java.util.concurrent.*;

/**
 * EmbeddingService
 *
 * Responsibilities:
 * - Convert enriched chunks into vector embeddings
 * - Batch processing for efficiency
 * - Retry + failure handling
 * - Normalize vectors for similarity search
 * - Prepare documents for vector DB ingestion
 *
 * Output:
 * - List of EmbeddingDocument (vector + metadata)
 */
public class EmbeddingService {

    // ==========================
    // CONFIGURATION
    // ==========================

    private static final int BATCH_SIZE = 32;
    private static final int MAX_RETRIES = 3;
    private static final int MAX_PARALLEL_BATCHES = 5;

    // ==========================
    // INFRA
    // ==========================

    private final ExecutorService executor =
            Executors.newFixedThreadPool(MAX_PARALLEL_BATCHES);

    private final EmbeddingClient embeddingClient = new EmbeddingClient();

    // ==========================
    // ENTRY POINT
    // ==========================

    public List<EmbeddingDocument> generateEmbeddings(List<CodeChunk> chunks) {

        List<List<CodeChunk>> batches = createBatches(chunks, BATCH_SIZE);

        List<CompletableFuture<List<EmbeddingDocument>>> futures = new ArrayList<>();

        for (List<CodeChunk> batch : batches) {
            futures.add(processBatchAsync(batch));
        }

        List<EmbeddingDocument> results = new ArrayList<>();

        for (CompletableFuture<List<EmbeddingDocument>> future : futures) {
            try {
                results.addAll(future.get());
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        return results;
    }

    // ==========================
    // BATCH PROCESSING
    // ==========================

    private CompletableFuture<List<EmbeddingDocument>> processBatchAsync(List<CodeChunk> batch) {

        return CompletableFuture.supplyAsync(() -> processBatchWithRetry(batch), executor);
    }

    private List<EmbeddingDocument> processBatchWithRetry(List<CodeChunk> batch) {

        int attempt = 0;

        while (attempt < MAX_RETRIES) {
            try {
                return processBatch(batch);
            } catch (Exception e) {
                attempt++;
                if (attempt >= MAX_RETRIES) {
                    return fallback(batch);
                }
            }
        }

        return fallback(batch);
    }

    private List<EmbeddingDocument> processBatch(List<CodeChunk> batch) {

        List<String> texts = new ArrayList<>();

        for (CodeChunk chunk : batch) {
            texts.add(buildEmbeddingText(chunk));
        }

        List<float[]> vectors = embeddingClient.embed(texts);

        List<EmbeddingDocument> docs = new ArrayList<>();

        for (int i = 0; i < batch.size(); i++) {

            CodeChunk chunk = batch.get(i);
            float[] vector = normalize(vectors.get(i));

            docs.add(buildDocument(chunk, vector));
        }

        return docs;
    }

    // ==========================
    // TEXT PREPARATION
    // ==========================

    /**
     * Combines code + metadata into embedding input
     */
    private String buildEmbeddingText(CodeChunk chunk) {

        StringBuilder sb = new StringBuilder();

        // Prefer LLM summary if available
        if (chunk.metadata.containsKey("llm_summary")) {
            sb.append(chunk.metadata.get("llm_summary")).append("\n");
        }

        // Add intent
        if (chunk.metadata.containsKey("llm_intent")) {
            sb.append("Intent: ").append(chunk.metadata.get("llm_intent")).append("\n");
        }

        // Add method signature info
        sb.append("Class: ").append(chunk.metadata.get("class")).append("\n");
        sb.append("Method: ").append(chunk.metadata.get("method")).append("\n");

        // Add code (main signal)
        sb.append(chunk.content);

        return sb.toString();
    }

    // ==========================
    // VECTOR NORMALIZATION
    // ==========================

    /**
     * Normalize vector (important for cosine similarity)
     */
    private float[] normalize(float[] vector) {

        double norm = 0.0;

        for (float v : vector) {
            norm += v * v;
        }

        norm = Math.sqrt(norm);

        if (norm == 0) return vector;

        float[] normalized = new float[vector.length];

        for (int i = 0; i < vector.length; i++) {
            normalized[i] = (float) (vector[i] / norm);
        }

        return normalized;
    }

    // ==========================
    // DOCUMENT CREATION
    // ==========================

    private EmbeddingDocument buildDocument(CodeChunk chunk, float[] vector) {

        EmbeddingDocument doc = new EmbeddingDocument();

        doc.id = UUID.randomUUID().toString();
        doc.vector = vector;

        // Metadata (important for filtering/search)
        doc.metadata = new HashMap<>(chunk.metadata);

        // Add searchable text
        doc.text = chunk.content;

        return doc;
    }

    // ==========================
    // FALLBACK HANDLING
    // ==========================

    private List<EmbeddingDocument> fallback(List<CodeChunk> batch) {

        List<EmbeddingDocument> docs = new ArrayList<>();

        for (CodeChunk chunk : batch) {

            docs.add(buildDocument(chunk, new float[768])); // empty vector fallback
        }

        return docs;
    }

    // ==========================
    // BATCHING UTILITY
    // ==========================

    private List<List<CodeChunk>> createBatches(List<CodeChunk> chunks, int batchSize) {

        List<List<CodeChunk>> batches = new ArrayList<>();

        for (int i = 0; i < chunks.size(); i += batchSize) {
            batches.add(chunks.subList(i, Math.min(i + batchSize, chunks.size())));
        }

        return batches;
    }

    // ==========================
    // EMBEDDING CLIENT
    // ==========================

    static class EmbeddingClient {

        public List<float[]> embed(List<String> texts) {

            // Replace with:
            // - OpenAI embeddings API
            // - Azure OpenAI embeddings
            // - AWS Bedrock Titan embeddings
            // - Local embedding model

            return mockEmbeddings(texts.size());
        }

        private List<float[]> mockEmbeddings(int size) {

            List<float[]> list = new ArrayList<>();

            for (int i = 0; i < size; i++) {
                float[] vec = new float[768];

                for (int j = 0; j < vec.length; j++) {
                    vec[j] = (float) Math.random();
                }

                list.add(vec);
            }

            return list;
        }
    }

    // ==========================
    // OUTPUT MODEL
    // ==========================

    static class EmbeddingDocument {
        String id;
        float[] vector;
        String text;
        Map<String, Object> metadata;
    }
}
