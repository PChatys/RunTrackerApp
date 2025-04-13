package com.example.run_track_app;

public class KalmanFilter {
    private double q = 0.00001;
    private double r = 0.0001;
    private double x = 0;
    private double p = 1;
    private double k;
    private boolean initialized = false;

    public double filter(double measurement) {
        if (!initialized) {
            x = measurement;
            initialized = true;
        }
        p = p + q;
        k = p / (p + r);
        x = x + k * (measurement - x);
        p = (1 - k) * p;
        return x;
    }

    public void reset() {
        x = 0;
        p = 1;
        initialized = false;
    }
}
