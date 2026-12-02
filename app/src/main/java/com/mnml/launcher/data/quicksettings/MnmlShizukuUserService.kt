package com.mnml.launcher.data.quicksettings

import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import androidx.annotation.Keep
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Lightweight Shizuku UserService instantiated on-demand inside Shizuku's user-authorized
 * shell process (UID 2000). Enables direct 1-tap Quick Settings toggles (Wi-Fi, Bluetooth,
 * Hotspot, NFC, Battery Saver) without root.
 */
@Keep
class MnmlShizukuUserService : IShizukuShellService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun exec(command: String?): Int {
        if (command.isNullOrBlank()) return -1
        return runCatching {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val drainOut = Thread { runCatching { process.inputStream.use { it.readBytes() } } }
            val drainErr = Thread { runCatching { process.errorStream.use { it.readBytes() } } }
            drainOut.start()
            drainErr.start()
            val finished = process.waitFor(4L, TimeUnit.SECONDS)
            if (!finished) {
                process.destroy()
                -2
            } else {
                drainOut.join(300L)
                drainErr.join(300L)
                process.exitValue()
            }
        }.getOrDefault(-1)
    }

    override fun toggleHotspot(enable: Boolean): Int {
        val binderResult = toggleHotspotViaTetheringConnector(enable)
        if (binderResult == 0) return 0
        if (!enable) {
            if (exec("cmd wifi stop-softap") == 0) return 0
        }
        return binderResult
    }

    override fun isHotspotEnabled(): Int = runCatching {
        val serviceManager = Class.forName("android.os.ServiceManager")
        val rawBinder = serviceManager
            .getMethod("getService", String::class.java)
            .invoke(null, "wifi") as? IBinder
            ?: return -1
        val wifiStub = Class.forName("android.net.wifi.IWifiManager\$Stub")
        val wifi = wifiStub
            .getMethod("asInterface", IBinder::class.java)
            .invoke(null, rawBinder)
            ?: return -1
        val state = wifi.javaClass.getMethod("getWifiApEnabledState").invoke(wifi) as? Int
            ?: return -1
        when (state) {
            12, 13 -> 1 // WIFI_AP_STATE_ENABLING / WIFI_AP_STATE_ENABLED
            10, 11 -> 0 // WIFI_AP_STATE_DISABLING / WIFI_AP_STATE_DISABLED
            else -> -1
        }
    }.getOrDefault(-1)

    /**
     * Calls Android's system `tethering` Binder service (`ITetheringConnector`) directly from
     * Shizuku's shell process (`com.android.shell`, UID 2000) to start or stop the user's
     * configured Wi-Fi Hotspot without opening Settings.
     */
    private fun toggleHotspotViaTetheringConnector(enable: Boolean): Int = runCatching {
        val serviceManager = Class.forName("android.os.ServiceManager")
        val rawBinder = serviceManager
            .getMethod("getService", String::class.java)
            .invoke(null, "tethering") as? IBinder
            ?: return -10

        val connectorStub = Class.forName("android.net.ITetheringConnector\$Stub")
        val connector = connectorStub
            .getMethod("asInterface", IBinder::class.java)
            .invoke(null, rawBinder)
            ?: return -11

        val listenerClass = Class.forName("android.net.IIntResultListener")
        val listenerStub = Class.forName("android.net.IIntResultListener\$Stub")

        val latch = CountDownLatch(1)
        var resultCode = -12
        val localBinder = object : Binder() {
            override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
                if (code == FIRST_CALL_TRANSACTION) {
                    runCatching {
                        data.enforceInterface("android.net.IIntResultListener")
                        resultCode = data.readInt()
                    }
                    latch.countDown()
                    return true
                }
                return super.onTransact(code, data, reply, flags)
            }
        }
        val listener = listenerStub
            .getMethod("asInterface", IBinder::class.java)
            .invoke(null, localBinder)
            ?: return -13

        val callerPkg = "com.android.shell"

        if (enable) {
            val parcel = buildWifiTetheringRequestParcel() ?: return -15
            val parcelClass = parcel.javaClass

            val invoked4 = runCatching {
                val m = connector.javaClass.getMethod(
                    "startTethering",
                    parcelClass,
                    String::class.java,
                    String::class.java,
                    listenerClass
                )
                m.invoke(connector, parcel, callerPkg, null, listener)
                true
            }.getOrDefault(false)

            val invoked3 = if (!invoked4) {
                runCatching {
                    val m = connector.javaClass.getMethod(
                        "startTethering",
                        parcelClass,
                        String::class.java,
                        listenerClass
                    )
                    m.invoke(connector, parcel, callerPkg, listener)
                    true
                }.getOrDefault(false)
            } else {
                true
            }

            if (!invoked3) return -16
        } else {
            val invoked4 = runCatching {
                val m = connector.javaClass.getMethod(
                    "stopTethering",
                    Int::class.javaPrimitiveType,
                    String::class.java,
                    String::class.java,
                    listenerClass
                )
                m.invoke(connector, 0, callerPkg, null, listener)
                true
            }.getOrDefault(false)

            val invoked3 = if (!invoked4) {
                runCatching {
                    val m = connector.javaClass.getMethod(
                        "stopTethering",
                        Int::class.javaPrimitiveType,
                        String::class.java,
                        listenerClass
                    )
                    m.invoke(connector, 0, callerPkg, listener)
                    true
                }.getOrDefault(false)
            } else {
                true
            }

            if (!invoked3) return -17
        }

        latch.await(3L, TimeUnit.SECONDS)
        resultCode
    }.getOrDefault(-18)

    private fun buildWifiTetheringRequestParcel(): Any? {
        val fromBuilder = runCatching {
            val builderClass = Class.forName("android.net.TetheringManager\$TetheringRequest\$Builder")
            val builder = builderClass.getConstructor(Int::class.javaPrimitiveType).newInstance(0)
            runCatching {
                builderClass
                    .getMethod("setShouldShowEntitlementUi", Boolean::class.javaPrimitiveType)
                    .invoke(builder, false)
            }
            val request = builderClass.getMethod("build").invoke(builder) ?: return@runCatching null
            request.javaClass.getMethod("getParcel").invoke(request)
        }.getOrNull()
        if (fromBuilder != null) return fromBuilder

        return runCatching {
            val parcelClass = Class.forName("android.net.TetheringRequestParcel")
            val parcel = parcelClass.getConstructor().newInstance()
            runCatching { parcelClass.getField("tetheringType").setInt(parcel, 0) }
            runCatching { parcelClass.getField("exemptFromEntitlementCheck").setBoolean(parcel, true) }
            runCatching { parcelClass.getField("showProvisioningUi").setBoolean(parcel, false) }
            parcel
        }.getOrNull()
    }
}
