package com.example.osutouchpad

import android.annotation.SuppressLint
import android.os.IBinder
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import java.lang.reflect.Method

class TouchInjectorService : ITouchInjector.Stub() {

    private val inputManagerInstance: Any?
    private val injectMethod2: Method?
    private val injectMethod3: Method?
    private var initError: String = "ok"

    init {
        var im: Any? = null
        var m2: Method? = null
        var m3: Method? = null
        try {
            val sm = Class.forName("android.os.ServiceManager")
            val getService = sm.getMethod("getService", String::class.java)
            val binder = getService.invoke(null, "input") as IBinder
            val stub = Class.forName("android.hardware.input.IInputManager\$Stub")
            val asInterface = stub.getMethod("asInterface", IBinder::class.java)
            im = asInterface.invoke(null, binder)

            for (method in im.javaClass.methods) {
                if (method.name == "injectInputEvent") {
                    val params = method.parameterTypes
                    if (params.size == 2 && InputEvent::class.java.isAssignableFrom(params[0])) {
                        m2 = method
                    } else if (params.size == 3 && InputEvent::class.java.isAssignableFrom(params[0])) {
                        m3 = method
                    }
                }
            }
            if (m2 == null && m3 == null) {
                initError = "no injectInputEvent method"
            }
        } catch (e: Throwable) {
            initError = e.message ?: e.javaClass.simpleName
        }
        inputManagerInstance = im
        injectMethod2 = m2
        injectMethod3 = m3
    }

    fun getStatus(): String {
        return if (inputManagerInstance != null && (injectMethod2 != null || injectMethod3 != null)) {
            "OK"
        } else {
            "ERR: $initError"
        }
    }

    @SuppressLint("Recycle")
    override fun injectTouch(action: Int, x: Float, y: Float, downTime: Long, eventTime: Long) {
        val im = inputManagerInstance ?: return
        val ev = MotionEvent.obtain(downTime, eventTime, action, x, y, 0).apply {
            source = InputDevice.SOURCE_TOUCHSCREEN
        }
        try {
            when {
                injectMethod2 != null -> injectMethod2.invoke(im, ev, 0)
                injectMethod3 != null -> injectMethod3.invoke(im, ev, 0, 0)
            }
        } catch (_: Throwable) {
        } finally {
            ev.recycle()
        }
    }

    override fun destroy() {
    }
}
