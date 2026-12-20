package com.example.osutouchpad

import android.annotation.SuppressLint
import android.os.IBinder
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import java.lang.reflect.Method

class TouchInjectorService : ITouchInjector.Stub() {

    private val inputManagerInstance: Any?
    private val injectMethod: Method?

    init {
        var im: Any? = null
        var method: Method? = null
        try {
            val sm = Class.forName("android.os.ServiceManager")
            val getService = sm.getMethod("getService", String::class.java)
            val binder = getService.invoke(null, "input") as IBinder
            val stub = Class.forName("android.hardware.input.IInputManager\$Stub")
            val asInterface = stub.getMethod("asInterface", IBinder::class.java)
            im = asInterface.invoke(null, binder)
            method = im.javaClass.getMethod(
                "injectInputEvent",
                InputEvent::class.java,
                Int::class.javaPrimitiveType
            )
        } catch (e: Throwable) {
            e.printStackTrace()
        }
        inputManagerInstance = im
        injectMethod = method
    }

    @SuppressLint("Recycle")
    override fun injectTouch(action: Int, x: Float, y: Float, downTime: Long, eventTime: Long) {
        val im = inputManagerInstance ?: return
        val method = injectMethod ?: return

        val ev = MotionEvent.obtain(
            downTime,
            eventTime,
            action,
            x,
            y,
            0
        ).apply {
            source = InputDevice.SOURCE_TOUCHSCREEN
        }

        try {
            method.invoke(im, ev, 0)
        } catch (e: Throwable) {
            e.printStackTrace()
        } finally {
            ev.recycle()
        }
    }

    override fun destroy() {
    }
}
