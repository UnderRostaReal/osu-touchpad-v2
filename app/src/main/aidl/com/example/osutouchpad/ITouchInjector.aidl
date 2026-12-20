package com.example.osutouchpad;

interface ITouchInjector {
    void injectTouch(int action, float x, float y, long downTime, long eventTime);
    void destroy();
}
