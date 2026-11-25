package com.contextlens.model.repomaps;

import com.fasterxml.jackson.annotation.JsonProperty;

public class CallEdge {

    @JsonProperty("caller")
    private String caller;

    @JsonProperty("callee")
    private String callee;

    public String getCaller() {
        return caller;
    }

    public void setCaller(String caller) {
        this.caller = caller;
    }

    public String getCallee() {
        return callee;
    }

    public void setCallee(String callee) {
        this.callee = callee;
    }
}
