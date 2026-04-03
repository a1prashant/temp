// ==========================
// FILE: LLMEnrichmentService.java
// ==========================

import java.util.*;
import java.util.concurrent.*;
import java.security.MessageDigest;

/**
 * LLMEnrichmentService
 *
 * Responsibilities:
 * - Enrich selected chunks using LLM
 * - Add high-value semantic metadata
 * - Handle batching, retries, caching, async execution
 *
 * Production Features:
 * - Selective enrichment
 * - Async parallel processing
 * - Retry + timeout
 * - Content-based caching
 * - Layer-aware prompt engineering
 */
public class LLMEnrichmentService {

    // ==========================
    // CONFIGURATION
    // ==========================

    private static final int MAX_PARALLEL_REQUESTS = 10;
    private static final int MAX_RETRIES = 3;
    private static final int TIMEOUT_MS = 5000;

    // ==========================
    // INFRA
    // ==========================

    private final ExecutorService executor =
            Executors.newFixedThreadPool(MAX_PARALLEL_REQUESTS);

    private final LLMClient llmClient = new LLMClient();

    // Simple in-memory cache (replace with Redis in prod)
    private final Map<String, LLMResponse> cache = new ConcurrentHashMap<>();

    // ==========================
    // ENTRY POINT
    // ==========================

    public List<CodeChunk> enrich(List<CodeC
