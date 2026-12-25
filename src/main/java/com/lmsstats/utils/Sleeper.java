package com.lmsstats.utils;

public final class Sleeper {

    private Sleeper() {
    }

    public static void sleep(int seconds) {
        try {
            Thread.sleep(seconds * 1000L);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }
}
