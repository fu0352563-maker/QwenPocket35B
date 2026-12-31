package com.qwenpocket;
public final class NativeBridge {
    static { System.loadLibrary("qwenpocket"); }
    public static native String status();
    public static native String loadModel(String absolutePath);
    public static native String generate(String prompt, int maxTokens);
    private NativeBridge() {}
}
