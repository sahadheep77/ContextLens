package com.contextlens.model.bundle;

import java.util.List;

public class ClassContext {

    private String classId;
    private String className;
    private List<String> fields;
    // TODO: Remove unused methods field (and its getter/setter) so JSON doesn't emit "methods": null.
    private List<MethodContext> methods;
    private List<String> methodSignatures;
    private String sourceCode;

    public ClassContext() {}

    public String getClassId() {
        return classId;
    }

    public void setClassId(String classId) {
        this.classId = classId;
    }

    public String getClassName() {
        return className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    public List<String> getFields() {
        return fields;
    }

    public void setFields(List<String> fields) {
        this.fields = fields;
    }

    public List<MethodContext> getMethods() {
        return methods;
    }

    public void setMethods(List<MethodContext> methods) {
        this.methods = methods;
    }

    public List<String> getMethodSignatures() {
        return methodSignatures;
    }

    public void setMethodSignatures(List<String> methodSignatures) {
        this.methodSignatures = methodSignatures;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public void setSourceCode(String sourceCode) {
        this.sourceCode = sourceCode;
    }
}
