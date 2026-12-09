package dev.nasmount

import android.content.Context
import android.net.ConnectivityManager
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

data class Server(val ip: String, val name: String?) {
    override fun toString() = if (name.isNullOrBlank()) ip else "$name ($ip)"
}

/** Procura servidores SMB: anuncios mDNS (_smb._tcp) + varredura da porta 445 na rede local /24. */
class Discovery(private val ctx: Context) {

    fun find(): List<Server> {
        val names = mutableMapOf<String, String>()
        val nsdThread = Thread { names.putAll(nsd(5000)) }.apply { start() }
        val open = scan445()
        nsdThread.join(7000)
        val ips = (open + names.keys).toSortedSet(compareBy { ipKey(it) })
        return ips.map { Server(it, names[it]) }
    }

    private fun ipKey(ip: String): Long =
        ip.split(".").fold(0L) { acc, p -> acc * 256 + (p.toLongOrNull() ?: 0) }

    fun localIpv4(): Pair<String, Int>? {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val lp = cm.getLinkProperties(cm.activeNetwork) ?: return null
        val la = lp.linkAddresses.firstOrNull { it.address is Inet4Address } ?: return null
        return la.address.hostAddress!! to la.prefixLength
    }

    private fun scan445(): List<String> {
        val (ip, _) = localIpv4() ?: return emptyList()
        val base = ip.substringBeforeLast(".")
        val found = Collections.synchronizedList(mutableListOf<String>())
        val pool = Executors.newFixedThreadPool(64)
        for (i in 1..254) {
            val target = "$base.$i"
            if (target == ip) continue
            pool.execute {
                try {
                    Socket().use { s ->
                        s.connect(InetSocketAddress(target, 445), 600)
                        found.add(target)
                    }
                } catch (_: Exception) {
                }
            }
        }
        pool.shutdown()
        pool.awaitTermination(15, TimeUnit.SECONDS)
        return found.toList()
    }

    @Suppress("DEPRECATION")
    private fun nsd(timeoutMs: Long): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val nsd = ctx.getSystemService(NsdManager::class.java) ?: return result
        val wifi = ctx.applicationContext.getSystemService(WifiManager::class.java)
        val lock = wifi?.createMulticastLock("nasmount")?.apply { setReferenceCounted(false); acquire() }
        val queue = LinkedBlockingQueue<NsdServiceInfo>()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onServiceFound(info: NsdServiceInfo) { queue.add(info) }
            override fun onServiceLost(info: NsdServiceInfo) {}
        }
        try {
            nsd.discoverServices("_smb._tcp", NsdManager.PROTOCOL_DNS_SD, listener)
            val end = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < end) {
                val info = queue.poll(200, TimeUnit.MILLISECONDS) ?: continue
                // resolve um por vez (o NsdManager nao aceita resolucoes simultaneas)
                val latch = CountDownLatch(1)
                nsd.resolveService(info, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(si: NsdServiceInfo, errorCode: Int) { latch.countDown() }
                    override fun onServiceResolved(si: NsdServiceInfo) {
                        val addr = si.host
                        if (addr is Inet4Address) synchronized(result) { result[addr.hostAddress!!] = si.serviceName }
                        latch.countDown()
                    }
                })
                latch.await(3, TimeUnit.SECONDS)
            }
        } catch (_: Exception) {
        } finally {
            try { nsd.stopServiceDiscovery(listener) } catch (_: Exception) {}
            lock?.release()
        }
        return result
    }

    companion object {
        fun port445Open(host: String, timeoutMs: Int = 3000): Boolean = try {
            Socket().use { it.connect(InetSocketAddress(host, 445), timeoutMs); true }
        } catch (_: Exception) {
            false
        }
    }
}
