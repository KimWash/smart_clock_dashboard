package com.kimwash.smartclock.data.ble

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.kimwash.smartclock.domain.PairedPhone
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 본딩된 아이폰(Bluetooth Classic)의 도달성(reachability)을 감시한다.
 *
 * iOS는 BLE 광고 MAC 주소를 주기적으로 랜덤화하고 백그라운드에서 안정적인 식별자를
 * 광고하지 않으므로, 패시브 BLE 스캔으로는 특정 아이폰을 지속적으로 식별할 수 없다.
 * 대신 한 번 Classic 페어링(본딩)해두면 발급되는 고정 identity 주소를 대상으로,
 * ACL 연결 브로드캐스트 + 주기적 SDP 프로빙(fetchUuidsWithSdp)을 조합해
 * "지금 근처에 있는지"를 근사한다. 디바운스(연속 실패 판정)는 상위(PresenceRepository)에서 처리한다.
 */
class BluetoothPresenceManager(private val context: Context) {

    private val adapter: BluetoothAdapter?
        get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private var job: Job? = null
    private var receiver: BroadcastReceiver? = null
    private var pendingProbe: CompletableDeferred<Boolean>? = null

    fun hasConnectPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
    }

    /** 이미 시스템 설정에서 페어링된(본딩된) 기기 목록. 아이폰 선택 UI에 사용. */
    fun bondedPhones(): List<PairedPhone> {
        if (!hasConnectPermission()) return emptyList()
        return runCatching {
            adapter?.bondedDevices.orEmpty().map { device ->
                PairedPhone(address = device.address, name = device.name ?: device.address)
            }
        }.getOrDefault(emptyList())
    }

    /**
     * [address] 기기 감시를 시작한다. 프로브/ACL 브로드캐스트가 있을 때마다
     * 도달 가능 여부([onSignal])를 콜백한다.
     */
    fun start(
        scope: CoroutineScope,
        address: String,
        probeIntervalMs: Long,
        probeTimeoutMs: Long,
        onSignal: (Boolean) -> Unit,
    ) {
        stop()
        if (!hasConnectPermission()) return
        val device = runCatching { adapter?.getRemoteDevice(address) }.getOrNull() ?: return

        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_UUID)
        }
        val r = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val extra = intent.deviceExtra()
                if (extra?.address != address) return
                when (intent.action) {
                    BluetoothDevice.ACTION_ACL_CONNECTED -> onSignal(true)
                    BluetoothDevice.ACTION_ACL_DISCONNECTED -> onSignal(false)
                    BluetoothDevice.ACTION_UUID -> {
                        val uuids = intent.uuidExtra()
                        pendingProbe?.complete(!uuids.isNullOrEmpty())
                    }
                }
            }
        }
        ContextCompat.registerReceiver(context, r, filter, ContextCompat.RECEIVER_EXPORTED)
        receiver = r

        job = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val reachable = probeOnce(device, probeTimeoutMs)
                onSignal(reachable)
                delay(probeIntervalMs)
            }
        }
    }

    /** SDP 재조회를 요청하고, 실제 무선 응답(ACTION_UUID)이 올 때까지 타임아웃 대기. */
    private suspend fun probeOnce(device: BluetoothDevice, timeoutMs: Long): Boolean {
        if (!hasConnectPermission()) return false
        val deferred = CompletableDeferred<Boolean>()
        pendingProbe = deferred
        val started = try {
            device.fetchUuidsWithSdp()
        } catch (_: SecurityException) {
            false
        }
        if (!started) return false
        return withTimeoutOrNull(timeoutMs) { deferred.await() } ?: false
    }

    fun stop() {
        job?.cancel()
        job = null
        receiver?.let { runCatching { context.unregisterReceiver(it) } }
        receiver = null
        pendingProbe = null
    }

    @Suppress("DEPRECATION")
    private fun Intent.deviceExtra(): BluetoothDevice? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }

    @Suppress("DEPRECATION")
    private fun Intent.uuidExtra(): Array<out android.os.Parcelable>? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableArrayExtra(BluetoothDevice.EXTRA_UUID, android.os.ParcelUuid::class.java)
        } else {
            getParcelableArrayExtra(BluetoothDevice.EXTRA_UUID)
        }
}
