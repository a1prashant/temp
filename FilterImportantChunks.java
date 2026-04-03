// ==========================
// FILE: FilterImportantChunks.java
// ==========================

import java.util.*;
import java.util.stream.Collectors;

/**
 * FilterImportantChunks
 *
 * Responsibilities:
 * - Select high-value chunks for LLM enrichment
 * - Reduce volume (e.g., 10,000 → ~2,000)
 * - Score chunks based on multiple signals
 *
 * Design:
 * - Deterministic (no LLM)
 * - Scoring-based (not just rules)
 * - Configurable thresholds
 * - Explainable decisions (important for debugging)
 */
public class FilterImportantChunks {

    // ==========================
    // CONFIGURATION
    // ==========================

    private static final int TARGET_PERCENTAGE = 20;   // keep top 20%
    private static final int MIN_SCORE_THRESHOLD = 30; // minimum importance score

    // Weight tuning (adjust based on your project)
    private static final int WEIGHT_LAYER = 25;
    private static final int WEIGHT_SIZE = 15;
    private static final int WEIGHT_CALLS = 20;
    private static final int WEIGHT_ANNOTATIONS = 20;
    private static final int WEIGHT_INTENT = 20;

    // ==========================
    // ENTRY POINT
    // ==========================

    public List<CodeChunk> filter(List<CodeChunk> chunks) {

        List<ScoredChunk> scoredChunks = new ArrayList<>();

        for (CodeChunk chunk : chunks) {
            int score = computeScore(chunk);
            scoredChunks.add(new ScoredChunk(chunk, score));
        }

        // Sort by score descending
        scoredChunks.sort((a, b) -> Integer.compare(b.score, a.score));

        // Determine cutoff
        int targetSize = (chunks.size() * TARGET_PERCENTAGE) / 100;

        List<CodeChunk> selected = new ArrayList<>();

        for (int i = 0; i < scoredChunks.size(); i++) {

            ScoredChunk sc = scoredChunks.get(i);

            if (i < targetSize || sc.score >= MIN_SCORE_THRESHOLD) {
                markAsImportant(sc.chunk, sc.score);
                selected.add(sc.chunk);
            } else {
                markAsSkipped(sc.chunk, sc.score);
            }
        }

        return selected;
    }

    // ==========================
    // SCORING ENGINE
    // ==========================

    private int computeScore(CodeChunk chunk) {

        int score = 0;

        score += scoreByLayer(chunk);
        score += scoreBySize(chunk);
        score += scoreByCalls(chunk);
        score += scoreByAnnotations(chunk);
        score += scoreByIntent(chunk);

        return score;
    }

    // ==========================
    // SCORING FACTORS
    // ==========================

    /**
     * Layer importance (very high signal)
     */
    private int scoreByLayer(CodeChunk chunk) {

        String layer = (String) chunk.metadata.get("layer");

        if (layer == null) return 0;

        switch (layer) {
            case "controller": return WEIGHT_LAYER;
            case "service": return WEIGHT_LAYER;
            case "repository": return WEIGHT_LAYER - 10;
            default: return 5;
        }
    }

    /**
     * Size importance (avoid too small or too large)
     */
    private int scoreBySize(CodeChunk chunk) {

        Integer size = (Integer) chunk.metadata.get("token_size");
        if (size == null) return 0;

        if (size > 400) return WEIGHT_SIZE;
        if (size > 200) return WEIGHT_SIZE - 5;
        if (size > 100) return WEIGHT_SIZE - 10;

        return 0;
    }

    /**
     * Method call density (indicates logic richness)
     */
    private int scoreByCalls(CodeChunk chunk) {

        List<String> calls = (List<String>) chunk.metadata.get("calls");

        if (calls == null) return 0;

        int count = calls.size();

        if (count > 10) return WEIGHT_CALLS;
        if (count > 5) return WEIGHT_CALLS - 5;
        if (count > 2) return WEIGHT_CALLS - 10;

        return 0;
    }

    /**
     * Annotation importance (Spring-heavy signals)
     */
    private int scoreByAnnotations(CodeChunk chunk) {

        List<String> annotations = (List<String>) chunk.metadata.get("annotations");

        if (annotations == null) return 0;

        int score = 0;

        for (String ann : annotations) {

            String a = ann.toLowerCase();

            if (a.contains("requestmapping") ||
                a.contains("getmapping") ||
                a.contains("postmapping")) {
                score += 10;
            }

            if (a.contains("transactional")) {
                score += 5;
            }

            if (a.contains("service") || a.contains("repository")) {
                score += 5;
            }
        }

        return Math.min(score, WEIGHT_ANNOTATIONS);
    }

    /**
     * Intent importance (semantic signal from chunking stage)
     */
    private int scoreByIntent(CodeChunk chunk) {

        String intent = (String) chunk.metadata.get("intent");

        if (intent == null) return 0;

        switch (intent) {
            case "api-layer": return WEIGHT_INTENT;
            case "business-logic": return WEIGHT_INTENT;
            case "data-access": return WEIGHT_INTENT - 5;
            default: return 5;
        }
    }

    // ==========================
    // MARKING / TRACEABILITY
    // ==========================

    private void markAsImportant(CodeChunk chunk, int score) {
        chunk.metadata.put("importance_score", score);
        chunk.metadata.put("important", true);
    }

    private void markAsSkipped(CodeChunk chunk, int score) {
        chunk.metadata.put("importance_score", score);
        chunk.metadata.put("important", false);
    }

    // ==========================
    // INTERNAL MODEL
    // ==========================

    static class ScoredChunk {
        CodeChunk chunk;
        int score;

        ScoredChunk(CodeChunk chunk, int score) {
            this.chunk = chunk;
            this.score = score;
        }
    }

    // ==========================
    // OPTIONAL: DEBUG / ANALYSIS
    // ==========================

    public void printTopChunks(List<CodeChunk> chunks, int topN) {

        List<CodeChunk> sorted = chunks.stream()
                .sorted((a, b) -> Integer.compare(
                        (int) b.metadata.getOrDefault("importance_score", 0),
                        (int) a.metadata.getOrDefault("importance_score", 0)
                ))
                .limit(topN)
                .collect(Collectors.toList());

        for (CodeChunk chunk : sorted) {
            System.out.println("Score: " + chunk.metadata.get("importance_score"));
            System.out.println("Method: " + chunk.metadata.get("method"));
            System.out.println("Layer: " + chunk.metadata.get("layer"));
            System.out.println("------------------------------------");
        }
    }
}
