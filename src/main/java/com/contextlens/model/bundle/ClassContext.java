package com.contextlens.model.bundle;

import java.util.List;

public class ClassContext {

    private String classId;
    private String className;
    private List<String> fields;
    private List<String> methodSignatures;

    public ClassContext() {
    }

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

    public List<String> getMethodSignatures() {
        return methodSignatures;
    }

    public void setMethodSignatures(List<String> methodSignatures) {
        this.methodSignatures = methodSignatures;
    }
}
