package app.lumisite.core.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Paquet 2 — synchro maître / esclave (Accueil > Synchro). Pure model, transport-agnostic (Nearby Connections P2P_STAR
 * in the app, a fake transport in JVM tests). Four layers are kept apart on purpose:
 *  - connexion : link to the peer (Nearby endpoint) — [Link];
 *  - alignement temporel : offset between monotonic clocks, from ping/pong round trips — [Clock];
 *  - capture : what the slave is recording — [Capture];
 *  - repère spatial : slaves do not share the master's site frame (they only timestamp) — [Frame].
 * Only the master records business surveys; slaves send monotonic timestamps and media.
 */
enum class SyncRole2 { SAISIE_MAITRE, CAPTATION_ESCLAVE }

enum class Link(val label: String) { CONNECTING("connexion…"), CONNECTED("connecté"), LOST("perdu") }

enum class Clock(val label: String) { NOT_ALIGNED("non aligné"), ALIGNING("alignement…"), ALIGNED("aligné") }

enum class Capture(val label: String) { IDLE("en attente"), CAPTURING("en capture"), STOPPED("arrêtée") }

enum class Frame(val label: String) { NOT_SHARED("repère non partagé (horodatage seul)") }

/** Messages exchanged as Nearby BYTES payloads (one JSON object each). Times are monotonic ns of the sender. */
@Serializable
sealed interface MeshMsg {
    @Serializable @SerialName("hello") data class Hello(val deviceId: String, val name: String, val role: SyncRole2, val timeBaseId: String, val proto: Int = 0) : MeshMsg
    @Serializable @SerialName("ping") data class Ping(val seq: Long, val tMasterTxNs: Long) : MeshMsg
    @Serializable @SerialName("pong") data class Pong(val seq: Long, val tMasterTxNs: Long, val tSlaveRxNs: Long, val tSlaveTxNs: Long) : MeshMsg
    @Serializable @SerialName("start") data class StartCapture(val captureId: String, val tMasterNs: Long) : MeshMsg
    @Serializable @SerialName("stop") data class StopCapture(val captureId: String, val tMasterNs: Long) : MeshMsg
    @Serializable @SerialName("status") data class Status(val capture: Capture, val tSlaveNs: Long, val timeBaseId: String, val gap: String? = null) : MeshMsg
    /** Announces a FILE payload: [payloadId] is the Nearby payload id, times in the slave clock. */
    /** v176d: master's « top de synchro »: every phone listens [windowMs] and emits its chirp + id. */
    @Serializable @SerialName("sync_round") data class SyncRound(val roundId: String, val tMasterNs: Long, val windowMs: Int, val counter: Int) : MeshMsg
    /** v176d: chirps heard by the slave during [roundId], in the slave's monotonic clock; [error] if the round failed. */
    @Serializable @SerialName("sync_result") data class SyncResult(val roundId: String, val emitterHex: String, val heard: List<HeardChirp>, val timeBaseId: String, val error: String? = null) : MeshMsg
    /** v176d: sensors detected and activated by the slave. */
    @Serializable @SerialName("sensors") data class Sensors(val list: List<SensorState>) : MeshMsg
    @Serializable @SerialName("media") data class Media(val payloadId: Long, val name: String, val tStartNs: Long, val tEndNs: Long, val bytes: Long, val sha256: String, val timeBaseId: String) : MeshMsg
    /** Master → slaves: the site and visit (session) this capture belongs to. */
    @Serializable @SerialName("visit_bind") data class VisitBind(val siteId: String, val visitId: String, val siteName: String? = null) : MeshMsg
    @Serializable @SerialName("visit_end") data class VisitEnd(val visitId: String) : MeshMsg
    @Serializable @SerialName("visit_ended") data class VisitEnded(val visitId: String) : MeshMsg
    /** Master → slave: clock offset (slave − master) once alignment is known. */
    @Serializable @SerialName("clock_info") data class ClockInfo(val offsetNs: Long, val uncertaintyNs: Long, val timeBaseId: String? = null) : MeshMsg

    /** Niveau B (v326, proto >= 2) : le site du maître (origine, rectangles) partagé aux esclaves. Jamais envoyé à un pair proto < 2. */
    @Serializable @SerialName("site_share") data class SiteShare(
        val siteId: String, val name: String, val origin: app.lumisite.core.geo.LatLon, val originSource: String,
        val rects: List<app.lumisite.core.model.BBox> = emptyList(), val ceilingHeightM: Double? = null,
    ) : MeshMsg
    /** Niveau B (v326, proto >= 2) : le réseau de cibles du site (même contenu que cibles.json). */
    @Serializable @SerialName("targets") data class Targets(val siteId: String, val network: app.lumisite.core.position.TargetNetwork) : MeshMsg

    companion object {
        /**
         * Niveau de protocole annoncé dans `hello` (v321+). Absent du JSON = 0 : pair d'avant, qui ne comprend que les messages
         * ci-dessus (l'iPhone les parle déjà). Un type de message NOUVEAU ne part jamais vers un pair qui n'a pas annoncé le niveau
         * requis ([minProto]) : un type inconnu fait rejeter tout le message par [decode].
         */
        const val PROTO = 2
        /** Niveau minimal que le pair doit avoir annoncé pour recevoir [m] : 2 pour les messages du niveau B, 0 pour tous les anciens. */
        fun minProto(m: MeshMsg): Int = when (m) { is SiteShare, is Targets -> 2; else -> 0 }
        private val json = Json { classDiscriminator = "type"; ignoreUnknownKeys = true; encodeDefaults = false }
        fun encode(m: MeshMsg): ByteArray = json.encodeToString(serializer(), m).toByteArray()
        fun decode(b: ByteArray): MeshMsg? = runCatching { json.decodeFromString(serializer(), b.decodeToString()) }.getOrNull()
    }
}

/**
 * NTP-like offset from one round trip: master sends at t0 (master clock), slave receives t1 / replies t2 (slave clock),
 * master receives t3. offset = slave − master ≈ ((t1 − t0) + (t2 − t3)) / 2, error ≤ rtt / 2.
 */
/** One identified chirp: emitter id (hex), emitter counter, detection instant in the listener's monotonic clock. */
@Serializable
data class HeardChirp(val emitterHex: String, val counter: Int, val tNs: Long)

@Serializable
data class SensorState(val kind: String, val label: String, val present: Boolean, val active: Boolean, val detail: String? = null) {
    val text: String get() = "$label : " + when { !present -> "absent"; active -> "actif"; else -> "présent, inactif" } + (detail?.let { " ($it)" } ?: "")
}

/** v176d: result of one acoustic round for one slave, as seen by the master. */
data class AudioOffset(val roundId: String, val masterHeardSlave: Boolean, val slaveHeardMaster: Boolean, val offsetNs: Long?, val uncertaintyNs: Long?, val error: String? = null) {
    fun text(name: String): String = when {
        error != null -> "$name : échec ($error)"
        offsetNs != null -> "$name : entendu, décalage %.1f ms ± %.1f".format(offsetNs / 1e6, (uncertaintyNs ?: 0) / 1e6)
        !masterHeardSlave && !slaveHeardMaster -> "$name : non entendu (ni par le maître, ni l'inverse)"
        !masterHeardSlave -> "$name : a entendu le maître, mais le maître ne l'a pas entendu"
        else -> "$name : entendu par le maître, mais n'a pas entendu le maître"
    }
}

/**
 * BeepBeep (Peng et al., 2007): A and B each emit one chirp and both record both. With tX(Y) = instant at which X hears
 * Y's chirp in X's clock, offset(B − A) = ((tB(A) + tB(B)) − (tA(A) + tA(B))) / 2: the propagation delay cancels out.
 * Each phone records itself through its own speaker → mic path, so the input latency is common to both terms.
 */
object SyncRoundCalc {
    /** Conservative uncertainty for 4 detections (~0.5 ms each); experimental, not a measured σ. */
    const val UNCERTAINTY_NS = 1_000_000L

    fun offset(roundId: String, counter: Int, masterHex: String, masterHeard: List<HeardChirp>, slaveHex: String, r: MeshMsg.SyncResult): AudioOffset {
        if (r.error != null) return AudioOffset(roundId, false, false, null, null, r.error)
        fun List<HeardChirp>.of(hex: String) = firstOrNull { it.emitterHex.equals(hex, true) && it.counter == counter }?.tNs
            ?: firstOrNull { it.emitterHex.equals(hex, true) }?.tNs
        val aa = masterHeard.of(masterHex); val ab = masterHeard.of(slaveHex)
        val ba = r.heard.of(masterHex); val bb = r.heard.of(slaveHex)
        val off = if (aa != null && ab != null && ba != null && bb != null) ((ba + bb) - (aa + ab)) / 2 else null
        return AudioOffset(roundId, ab != null, ba != null, off, off?.let { UNCERTAINTY_NS })
    }
}

/** v176d: sensors a slave must detect, journal and activate (§ 17, D4). */
object SensorInventory {
    val KINDS = listOf("MICRO" to "Micro", "ACCEL" to "Accéléromètre", "GYRO" to "Gyroscope", "MAGNETO" to "Magnétomètre", "BARO" to "Baromètre", "DEPTH" to "Profondeur (ToF)")

    /** [present] / [active] by kind; every kind of [KINDS] is listed, absent ones included. */
    fun report(present: Map<String, String?>, active: Set<String>): List<SensorState> =
        KINDS.map { (k, l) -> SensorState(k, l, k in present, k in active && k in present, present[k]) }
}

/** v176d: what blocks Nearby discovery (HyperOS cuts scanning without these): one explicit message per missing item. */
object SyncPrereq {
    fun messages(locationOn: Boolean, scanGranted: Boolean, nearbyWifiGranted: Boolean, batteryExempt: Boolean, sdk: Int): List<String> = buildList {
        if (!locationOn) add("Localisation du téléphone désactivée : activez-la (Nearby ne trouve aucun appareil sans elle).")
        if (sdk >= 31 && !scanGranted) add("Autorisation « Appareils à proximité » (BLUETOOTH_SCAN) refusée : accordez-la dans Réglages > Applis > LumiSite.")
        if (sdk >= 33 && !nearbyWifiGranted) add("Autorisation NEARBY_WIFI_DEVICES refusée : accordez-la dans Réglages > Applis > LumiSite.")
        if (!batteryExempt) add("Optimisation de batterie active : excluez LumiSite (sinon la découverte et la capture sont coupées en arrière-plan, HyperOS).")
    }
}

data class ClockSample(val tMasterNs: Long, val offsetNs: Long, val rttNs: Long)

object ClockAlign {
    const val MIN_SAMPLES = 3
    /** Max half round trip accepted as « aligné » (Nearby over Bluetooth/Wi-Fi: tens of ms; acoustic beacons stay the fine marker). */
    const val MAX_UNCERTAINTY_NS = 50_000_000L
    const val WINDOW = 20

    fun sample(p: MeshMsg.Pong, tMasterRxNs: Long): ClockSample? {
        val rtt = (tMasterRxNs - p.tMasterTxNs) - (p.tSlaveTxNs - p.tSlaveRxNs)
        if (rtt < 0) return null
        return ClockSample(p.tMasterTxNs, ((p.tSlaveRxNs - p.tMasterTxNs) + (p.tSlaveTxNs - tMasterRxNs)) / 2, rtt)
    }

    /** Best estimate = the sample with the smallest round trip in the window; its uncertainty is rtt / 2. */
    fun best(samples: List<ClockSample>): ClockSample? = samples.takeLast(WINDOW).minByOrNull { it.rttNs }

    fun state(samples: List<ClockSample>): Clock {
        val b = best(samples) ?: return Clock.NOT_ALIGNED
        return if (samples.size >= MIN_SAMPLES && b.rttNs / 2 <= MAX_UNCERTAINTY_NS) Clock.ALIGNED else Clock.ALIGNING
    }
}

data class Peer(
    val endpointId: String,
    val name: String,
    val link: Link = Link.CONNECTING,
    val samples: List<ClockSample> = emptyList(),
    val capture: Capture = Capture.IDLE,
    val lastHeardNs: Long = 0,
    val deviceId: String? = null,
    val timeBaseId: String? = null,
    val media: Int = 0,
    val frame: Frame = Frame.NOT_SHARED,
    /** Nearby link open (independent of [link], which turns LOST after a silence): pings keep going so it can recover. */
    val transport: Boolean = false,
    val sensors: List<SensorState> = emptyList(),
    val audio: AudioOffset? = null,
    /** Niveau de protocole annoncé par le pair dans son `hello` (0 = rien annoncé). */
    val proto: Int = 0,
) {
    val clock: Clock get() = if (link == Link.CONNECTED) ClockAlign.state(samples) else Clock.NOT_ALIGNED
    val offsetNs: Long? get() = ClockAlign.best(samples)?.offsetNs
    val uncertaintyNs: Long? get() = ClockAlign.best(samples)?.let { it.rttNs / 2 }
    /** « synchronisé » = connected AND clock aligned; capture and spatial frame are reported separately. */
    val synced: Boolean get() = link == Link.CONNECTED && clock == Clock.ALIGNED
}

/**
 * Event worth journaling (link change, alignment change, capture change, media received).
 * [what] is appended to synchro.ndjson as is (raw values kept for post-analysis); [screen], when set, is the
 * readable variant shown on the Sync screens (build 199: the raw monotonic-clock offset is never displayed).
 */
data class MeshLog(val tNs: Long, val endpointId: String, val what: String, val screen: String? = null)

/**
 * Master-side state machine. Every transition is returned as [MeshLog] so the caller can journal it (append-only).
 * A peer silent for more than [LOST_AFTER_NS] is « perdu »: it is never shown as still synchronised.
 */
class MasterMesh(val deviceId: String) {
    companion object {
        const val PING_PERIOD_NS = 5_000_000_000L
        const val LOST_AFTER_NS = 15_000_000_000L
    }

    var peers: Map<String, Peer> = emptyMap(); private set
    var captureId: String? = null; private set
    private var seq = 0L

    private fun put(p: Peer) { peers = peers + (p.endpointId to p) }

    private fun change(old: Peer?, new: Peer, tNs: Long): List<MeshLog> = buildList {
        put(new)
        if (old?.link != new.link) add(MeshLog(tNs, new.endpointId, "connexion : ${new.link.label}"))
        if (old?.clock != new.clock) {
            val off = new.offsetNs?.takeIf { new.clock == Clock.ALIGNED }
            add(MeshLog(tNs, new.endpointId, "alignement : ${new.clock.label}" +
                (off?.let { " (décalage %.1f ms ± %.1f ms)".format(it / 1e6, (new.uncertaintyNs ?: 0) / 1e6) } ?: ""),
                screen = off?.let { "alignement : ${SyncDisplay.alignmentText(it, new.uncertaintyNs)}" }))
        }
        if (old?.capture != new.capture) add(MeshLog(tNs, new.endpointId, "capture : ${new.capture.label}"))
    }

    private var round: MeshMsg.SyncRound? = null
    private var ownHex: String? = null
    private var ownHeard: List<HeardChirp>? = null
    private val slaveResults = HashMap<String, MeshMsg.SyncResult>()

    /** v176d: sends the round to every connected slave; the master runs its own AudioSync.round meanwhile. */
    fun syncRound(roundId: String, counter: Int, windowMs: Int, tNs: Long): Pair<List<MeshLog>, List<Pair<String, MeshMsg>>> {
        val r = MeshMsg.SyncRound(roundId, tNs, windowMs, counter)
        round = r; ownHeard = null; slaveResults.clear()
        peers = peers.mapValues { (_, p) -> p.copy(audio = null) }
        val to = peers.values.filter { it.link == Link.CONNECTED }.map { it.endpointId }
        return listOf(MeshLog(tNs, "local", "top de synchro $roundId envoyé à ${to.size} esclave(s)")) to to.map { it to r }
    }

    /** The master's own detections for the current round. */
    fun onOwnRound(roundId: String, masterHex: String, heard: List<HeardChirp>, tNs: Long): List<MeshLog> {
        if (round?.roundId != roundId) return emptyList()
        ownHex = masterHex; ownHeard = heard
        return listOf(MeshLog(tNs, "local", "maître : ${heard.size} chirp(s) identifié(s)")) + recompute(tNs)
    }

    private fun recompute(tNs: Long): List<MeshLog> {
        val r = round ?: return emptyList(); val hex = ownHex ?: return emptyList(); val mine = ownHeard ?: return emptyList()
        return slaveResults.mapNotNull { (id, res) ->
            val p = peers[id] ?: return@mapNotNull null
            val a = SyncRoundCalc.offset(r.roundId, r.counter, hex, mine, res.emitterHex, res)
            peers = peers + (id to p.copy(audio = a))
            MeshLog(tNs, id, a.text(p.name))
        }
    }

    /** Le maître annonce aussi son niveau de protocole (hello), envoyé à chaque pair connecté. */
    fun hello(name: String, timeBaseId: String) = MeshMsg.Hello(deviceId, name, SyncRole2.SAISIE_MAITRE, timeBaseId, MeshMsg.PROTO)

    /** Faux tant que [id] n'a pas annoncé le niveau requis par [m] : ne rien lui envoyer de nouveau. */
    /** Destinataires de [m] : les pairs à lien ouvert qui ont annoncé le niveau requis (tous, pour un message ancien). */
    fun broadcastShare(m: MeshMsg): List<Pair<String, MeshMsg>> = peers.values.filter { it.transport && canSend(it.endpointId, m) }.map { it.endpointId to m }

    private var sharedSite: MeshMsg.SiteShare? = null
    private var sharedTargets: MeshMsg.Targets? = null

    /** Le site (et, s'il existe, son réseau de cibles) que le maître partage ; remplace le précédent. Rien ne part avant [sharesFor] / [broadcastShares]. */
    fun setShare(site: MeshMsg.SiteShare, targets: MeshMsg.Targets?) { sharedSite = site; sharedTargets = targets }

    /** Messages de partage pour [id], dans l'ordre : `site_share` puis `targets`. Vide sans partage ou tant que le pair n'a pas annoncé proto >= 2. */
    fun sharesFor(id: String): List<MeshMsg> {
        val site = sharedSite ?: return emptyList()
        return listOfNotNull(site, sharedTargets).filter { canSend(id, it) }
    }

    /** Partage à tous les pairs à lien ouvert qui l'acceptent (à appeler quand le partage change ou à l'annonce d'un pair `hello`). */
    fun broadcastShares(): List<Pair<String, MeshMsg>> =
        peers.values.filter { it.transport }.flatMap { p -> sharesFor(p.endpointId).map { p.endpointId to it } }

    fun canSend(id: String, m: MeshMsg, required: Int = MeshMsg.minProto(m)): Boolean = (peers[id]?.proto ?: 0) >= required

    fun onConnecting(id: String, name: String, tNs: Long) = change(peers[id], (peers[id] ?: Peer(id, name)).copy(name = name, link = Link.CONNECTING, lastHeardNs = tNs), tNs)

    fun onConnected(id: String, tNs: Long) = peers[id]?.let { change(it, it.copy(link = Link.CONNECTED, lastHeardNs = tNs, transport = true), tNs) } ?: emptyList()

    fun onDisconnected(id: String, tNs: Long) = peers[id]?.let { change(it, it.copy(link = Link.LOST, transport = false), tNs) } ?: emptyList()

    /** Pings to send now: one per open Nearby link, including peers shown « perdu » after a silence (they may answer again). */
    fun pings(tNs: Long): List<Pair<String, MeshMsg.Ping>> =
        peers.values.filter { it.transport }.map { it.endpointId to MeshMsg.Ping(++seq, tNs) }

    /** Marks silent peers as lost. */
    fun tick(tNs: Long): List<MeshLog> = peers.values.filter { it.link == Link.CONNECTED && tNs - it.lastHeardNs > LOST_AFTER_NS }
        .flatMap { change(it, it.copy(link = Link.LOST), tNs) }

    fun start(captureId: String, tNs: Long): List<Pair<String, MeshMsg>> {
        this.captureId = captureId
        return peers.values.filter { it.transport }.map { it.endpointId to MeshMsg.StartCapture(captureId, tNs) }
    }

    fun stop(tNs: Long): List<Pair<String, MeshMsg>> {
        val id = captureId ?: return emptyList()
        captureId = null
        return peers.values.filter { it.transport }.map { it.endpointId to MeshMsg.StopCapture(id, tNs) }
    }

    /** Message from a slave. Returns logs, plus a StartCapture to send if a capture is running and the slave just joined. */
    fun onMessage(id: String, m: MeshMsg, tNs: Long): Pair<List<MeshLog>, MeshMsg?> {
        val p = peers[id] ?: return emptyList<MeshLog>() to null
        var reply: MeshMsg? = null
        val n = when (m) {
            is MeshMsg.Hello -> { if (captureId != null) reply = MeshMsg.StartCapture(captureId!!, tNs); p.copy(deviceId = m.deviceId, timeBaseId = m.timeBaseId, name = m.name, proto = m.proto,
                samples = if (p.timeBaseId != null && p.timeBaseId != m.timeBaseId) emptyList() else p.samples) }
            is MeshMsg.Pong -> ClockAlign.sample(m, tNs)?.let { s -> p.copy(samples = (p.samples + s).takeLast(ClockAlign.WINDOW)) } ?: p
            // A new time base on the slave (restart) invalidates the clock samples: no silent continuity.
            is MeshMsg.Status -> if (p.timeBaseId != null && p.timeBaseId != m.timeBaseId) p.copy(capture = m.capture, timeBaseId = m.timeBaseId, samples = emptyList())
                else p.copy(capture = m.capture, timeBaseId = m.timeBaseId)
            is MeshMsg.Media -> p.copy(media = p.media + 1)
            is MeshMsg.Sensors -> p.copy(sensors = m.list)
            else -> p
        }.copy(link = Link.CONNECTED, lastHeardNs = tNs)
        val logs = change(p, n, tNs).toMutableList()
        if (m is MeshMsg.Status && m.gap != null) logs += MeshLog(tNs, id, "interruption : ${m.gap}")
        if (m is MeshMsg.Media) logs += MeshLog(tNs, id, "média annoncé : ${m.name} (${m.bytes} o)")
        if (m is MeshMsg.Sensors) logs += MeshLog(tNs, id, "capteurs : " + m.list.joinToString { it.text })
        if (m is MeshMsg.SyncResult && m.roundId == round?.roundId) {
            slaveResults[id] = m
            logs += MeshLog(tNs, id, "résultat du top : ${m.heard.size} chirp(s)" + (m.error?.let { " · $it" } ?: ""))
            logs += recompute(tNs)
        }
        return logs to reply
    }

    data class Summary(val connected: Int, val synced: Int, val capturing: Int, val lost: Int) {
        /** « 0 appareil » with no slave; otherwise « k/N synchronisé(s) » where N = connected slaves. */
        val text: String get() = when {
            connected == 0 && lost == 0 -> "0 appareil"
            connected == 0 -> "0 appareil connecté · $lost perdu(s)"
            else -> "$synced/$connected synchronisé(s) · $capturing en capture" + (if (lost > 0) " · $lost perdu(s)" else "")
        }
        val allSynced: Boolean get() = connected > 0 && synced == connected
    }

    fun summary(): Summary = peers.values.let { v ->
        Summary(v.count { it.link == Link.CONNECTED }, v.count { it.synced }, v.count { it.link == Link.CONNECTED && it.capture == Capture.CAPTURING }, v.count { it.link == Link.LOST })
    }
}

/** Slave side: answers pings with its own monotonic clock and follows start/stop orders. */
class SlaveMesh(val deviceId: String, val name: String, var timeBaseId: String) {
    var capture: Capture = Capture.IDLE; private set
    var captureId: String? = null; private set
    var masterConnected = false; private set
    var lastPingNs: Long = 0; private set

    fun hello() = MeshMsg.Hello(deviceId, name, SyncRole2.CAPTATION_ESCLAVE, timeBaseId, MeshMsg.PROTO)

    var receivedSite: MeshMsg.SiteShare? = null; private set
    var receivedTargets: app.lumisite.core.position.TargetNetwork? = null; private set
    var shareProblem: String? = null; private set
    val shareComplete: Boolean get() = receivedSite != null && receivedTargets != null
    /** Réseau reçu avant son site : gardé jusqu'à l'arrivée du site (l'ordre des paquets n'est pas garanti de bout en bout). */
    private var earlyTargets: MeshMsg.Targets? = null

    /** Messages de partage (v326+) : contrôlés par [ShareGuard], jamais appliqués s'ils sont refusés ; aucune réponse n'est envoyée. */
    private fun onShare(m: MeshMsg) {
        val problem = ShareGuard.problem(m)
        if (problem != null) { shareProblem = problem; return }
        shareProblem = null
        when (m) {
            is MeshMsg.SiteShare -> {
                if (receivedSite?.siteId != m.siteId) receivedTargets = null
                receivedSite = m
                earlyTargets?.takeIf { it.siteId == m.siteId }?.let { receivedTargets = it.network }
                earlyTargets = null
            }
            is MeshMsg.Targets -> if (receivedSite?.siteId == m.siteId) receivedTargets = m.network
                else if (receivedSite == null) earlyTargets = m
                else shareProblem = "réseau de cibles d'un autre site que celui reçu"
            else -> {}
        }
    }

    /** Reconnexion : l'heure du dernier ping d'avant la coupure ne compte plus (sinon « maître perdu » aussitôt, boucle du 30/11). */
    fun onConnected() { masterConnected = true; lastPingNs = 0 }
    fun onDisconnected() { masterConnected = false }

    fun finishCapture() { capture = Capture.STOPPED; captureId = null }

    /** Returns the reply to send (pong / status), or null. [tRxNs] = reception time, [now] gives the send time. */
    /** The master is « perdu » for the slave when no ping arrived for [MasterMesh.LOST_AFTER_NS]: reconnect. */
    fun masterSilent(tNs: Long): Boolean = masterConnected && lastPingNs > 0 && tNs - lastPingNs > MasterMesh.LOST_AFTER_NS

    fun onMessage(m: MeshMsg, tRxNs: Long, now: () -> Long): MeshMsg? = when (m) {
        is MeshMsg.Ping -> { lastPingNs = tRxNs; MeshMsg.Pong(m.seq, m.tMasterTxNs, tRxNs, now()) }
        is MeshMsg.StartCapture -> { capture = Capture.CAPTURING; captureId = m.captureId; MeshMsg.Status(capture, now(), timeBaseId) }
        is MeshMsg.StopCapture -> if (m.captureId == captureId) { finishCapture(); MeshMsg.Status(capture, now(), timeBaseId) } else null
        is MeshMsg.SiteShare, is MeshMsg.Targets -> { onShare(m); null }
        else -> null
    }
}

/**
 * Contrôle à la réception des messages de partage (v326) : un message mal formé ou absurde est refusé avec sa raison, jamais appliqué.
 * Null = recevable.
 */
object ShareGuard {
    const val MAX_NAME = 200
    const val MAX_TARGETS = 500
    const val MAX_RECTS = 50
    const val MAX_CEILING_M = 30.0

    fun problem(m: MeshMsg): String? = when (m) {
        is MeshMsg.SiteShare -> siteProblem(m)
        is MeshMsg.Targets -> targetsProblem(m)
        else -> null
    }

    private fun validLatLon(lat: Double, lon: Double) = lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0

    private fun siteProblem(m: MeshMsg.SiteShare): String? = when {
        m.siteId.isBlank() -> "identifiant de site vide"
        m.name.length > MAX_NAME -> "nom de site trop long"
        !validLatLon(m.origin.lat, m.origin.lon) -> "origine du site invalide"
        m.rects.size > MAX_RECTS -> "trop de rectangles"
        m.rects.any { !validLatLon(it.south, it.west) || !validLatLon(it.north, it.east) || it.south > it.north || it.west > it.east } -> "rectangle du site invalide"
        m.ceilingHeightM != null && !(m.ceilingHeightM.isFinite() && m.ceilingHeightM in 0.0..MAX_CEILING_M) -> "hauteur sous plafond invalide"
        else -> null
    }

    private fun targetsProblem(m: MeshMsg.Targets): String? {
        if (m.siteId.isBlank()) return "identifiant de site vide"
        if (m.network.siteId != null && m.network.siteId != m.siteId) return "réseau de cibles d'un autre site"
        if (m.network.targets.size > MAX_TARGETS) return "trop de cibles"
        return app.lumisite.core.position.TargetNetworks.problems(m.network).firstOrNull()
    }
}

/** Construction du partage depuis le site du maître, et interrupteur (v328). */
object ShareBuild {
    /** Interrupteur du partage (réglage `lumisite_partage_site`) : éteint sauf valeur exactement « 1 ». */
    fun enabled(setting: String?): Boolean = setting?.trim() == "1"

    /**
     * `site_share` du site, et `targets` si son réseau est non vide et utilisable. Le réseau part avec l'identifiant du site partagé
     * (le réseau garde parfois l'identifiant d'une session ou d'un autre téléphone).
     */
    fun from(site: app.lumisite.core.model.Site, network: app.lumisite.core.position.TargetNetwork?): Pair<MeshMsg.SiteShare, MeshMsg.Targets?> {
        val share = MeshMsg.SiteShare(site.id, site.name, site.origin, site.originSource, site.rects, site.ceilingHeightM)
        val net = network?.takeIf { it.targets.isNotEmpty() }?.copy(siteId = site.id)
            ?.takeIf { app.lumisite.core.position.TargetNetworks.problems(it).isEmpty() }
        return share to net?.let { MeshMsg.Targets(site.id, it) }
    }
}
