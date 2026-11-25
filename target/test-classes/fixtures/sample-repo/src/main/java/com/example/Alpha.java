package com.example;

public class Alpha {

    private int value;

    public void helperA() {
        System.out.println("helperA");
    }

    public void target() {
        helperA();
    }

    public void cycleA() {
        new com.example.Beta().cycleB();
    }

    public int factorial(int n) {
        if (n <= 1) return 1;
        return n * factorial(n - 1);
    }
}
