package com.example;

public class Beta {

    public void callTarget() {
        new com.example.Alpha().target();
    }

    public void cycleB() {
        new com.example.Alpha().cycleA();
    }
}
