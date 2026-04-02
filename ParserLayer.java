// ==========================
    }

    private List<CodeChunk> processClass(ClassOrInterfaceDeclaration cls, Path filePath) {
        List<CodeChunk> chunks = new ArrayList<>();

        String className = cls.getNameAsString();

        for (MethodDeclaration method : cls.getMethods()) {
            CodeChunk chunk = processMethod(method, className, filePath);
            chunks.add(chunk);
        }

        return chunks;
    }

    private CodeChunk processMethod(MethodDeclaration method, String className, Path filePath) {
        CodeChunk chunk = new CodeChunk();

        chunk.content = method.toString();

        Map<String, Object> meta = chunk.metadata;

        meta.put("file", filePath.toString());
        meta.put("class", className);
        meta.put("method", method.getNameAsString());
        meta.put("returns", method.getType().asString());

        List<String> params = new ArrayList<>();
        method.getParameters().forEach(p -> params.add(p.toString()));
        meta.put("parameters", params);

        meta.put("annotations", extractAnnotations(method));
        meta.put("dependencies", extractDependencies(method));
        meta.put("calls", extractMethodCalls(method));
        meta.put("fields_used", extractFieldAccess(method));

        return chunk;
    }

    private List<String> extractAnnotations(NodeWithAnnotations<?> node) {
        List<String> list = new ArrayList<>();
        node.getAnnotations().forEach(a -> list.add(a.getNameAsString()));
        return list;
    }

    private List<String> extractDependencies(MethodDeclaration method) {
        Set<String> deps = new HashSet<>();

        method.findAll(ClassOrInterfaceType.class)
                .forEach(t -> deps.add(t.getNameAsString()));

        return new ArrayList<>(deps);
    }

    private List<String> extractMethodCalls(MethodDeclaration method) {
        List<String> calls = new ArrayList<>();

        method.findAll(MethodCallExpr.class).forEach(call -> {
            calls.add(call.getNameAsString());
        });

        return calls;
    }

    private List<String> extractFieldAccess(MethodDeclaration method) {
        List<String> fields = new ArrayList<>();

        method.findAll(FieldAccessExpr.class).forEach(f -> {
            fields.add(f.getNameAsString());
        });

        return fields;
    }
}