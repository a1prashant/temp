# 🚀 CodeRAG Pipeline

> Transform your codebase into **searchable intelligence** using structured parsing, smart chunking, selective LLM enrichment, and vector embeddings.

---

## 📌 Overview

**CodeRAG Pipeline** is a scalable system designed to:

- Parse Java (Spring Boot) codebases
- Convert code into structured chunks
- Enrich with semantic understanding (LLM)
- Generate embeddings
- Enable high-quality semantic search & RAG

---

## 🧱 Architecture

```

ParserLayer
↓
ChunkingEngine
↓
FilterImportantChunks
↓
LLMEnrichmentService
↓
EmbeddingService
↓
Vector DB (OpenSearch / FAISS)

```

---

## 🔄 Pipeline Breakdown

### 1. ParserLayer
- Uses AST (JavaParser)
- Extracts method-level chunks
- Captures metadata:
  - class, method, parameters
  - annotations
  - dependencies
  - method calls
  - layer (controller/service/repository)

---

### 2. ChunkingEngine
- Splits large methods intelligently

**Strategies:**
- Semantic (if/loops/try)
- Structured (line grouping)
- Token fallback

**Adds:**
- token_size
- intent
- summary (basic)
- semantic_calls

---

### 3. FilterImportantChunks
- Reduces chunk volume for LLM

**Example:**
```

10,000 → 2,000 chunks

````

**Scoring based on:**
- Layer importance
- Method complexity
- Calls & annotations
- Intent

---

### 4. LLMEnrichmentService
- Adds deep semantic understanding

**Enhancements:**
- llm_summary
- llm_intent
- keywords
- developer questions

**Features:**
- Async processing
- Retry & timeout
- Caching (critical for cost)

---

### 5. EmbeddingService
- Converts enriched chunks into vectors

**Input:**
- summary + metadata + code

**Output:**
```json
{
  "id": "...",
  "vector": [...],
  "text": "...",
  "metadata": {...}
}
````

---

### 6. Vector Database

Store embeddings in:

* OpenSearch (recommended)
* FAISS
* Pinecone / Milvus (optional)

---

## 🧠 Key Principles

### ✔ Separation of Concerns

Each stage is independent and replaceable.

### ✔ Cost Optimization

Only important chunks go to LLM.

### ✔ Deterministic Core

Parser + Chunking are stable and predictable.

### ✔ Scalable Design

* Batch processing
* Async execution
* Parallel pipelines

### ✔ Metadata-Driven Search

Rich metadata improves retrieval quality.

---

## ⚙️ Tech Stack

### Core

* Java
* JavaParser (AST)

### AI / LLM

* OpenAI / Azure OpenAI
* AWS Bedrock (Titan)
* Local LLMs (optional)

### Vector DB

* OpenSearch
* FAISS

---

## 📊 Example Flow

```
UserService.java
     ↓
Parser → 120 methods
     ↓
Chunking → 300 chunks
     ↓
Filter → 80 important chunks
     ↓
LLM → enriched chunks
     ↓
Embedding → vectors
     ↓
Stored in OpenSearch
```

---

## 🚀 Use Cases

* 🔍 Code Search Engines
* 🤖 Developer Copilots
* 📚 Internal Knowledge Systems
* 🧠 Codebase Understanding Tools

---

## 🔮 Future Enhancements

* AST-based semantic chunking
* Redis caching for LLM responses
* Hybrid search (BM25 + vector)
* Reranking layer
* Natural language → code query understanding

---

## 🧩 Project Structure (Suggested)

```
src/
 ├── parser/
 │    └── ParserLayer.java
 ├── chunking/
 │    └── ChunkingEngine.java
 ├── filter/
 │    └── FilterImportantChunks.java
 ├── enrichment/
 │    └── LLMEnrichmentService.java
 ├── embedding/
 │    └── EmbeddingService.java
 └── model/
      └── CodeChunk.java
```

---

## 🧠 One-Line Summary

> CodeRAG Pipeline turns raw code into **AI-ready, searchable knowledge**.

---

## 📄 License

Internal / TBD

---

## 🤝 Contributions

Open for improvements:

* better scoring strategies
* improved prompts
* new embedding providers
* performance optimizations

---

```
```
