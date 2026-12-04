package com.happypuppy.astroblaster.sim

class AstroEngine(seed: Long = 0xA570_B1A5_731L) {
    companion object {
        const val STEP = 1f / 60f
        const val MAX_RAW_DT = 0.05f
        const val MAX_SUBSTEPS = 4
    }

    val sim = AstroSimulation(seed)
    private var accumulator = 0f
    private val pendingEvents = mutableListOf<SimEvent>()
    private var lastSnapshot: HudSnapshot = sim.buildHudSnapshot()
    private var hudDirty: Boolean = true

    fun update(rawDt: Float, input: InputState): Int {
        val clamped = rawDt.coerceIn(0f, MAX_RAW_DT)
        accumulator += clamped
        var steps = 0
        while (accumulator >= STEP && steps < MAX_SUBSTEPS) {
            sim.stepFixed(input, STEP, pendingEvents)
            input.clearOneShots()
            accumulator -= STEP
            steps += 1
        }
        val nextSnap = sim.buildHudSnapshot()
        if (nextSnap != lastSnapshot) {
            lastSnapshot = nextSnap
            hudDirty = true
        }
        return steps
    }

    fun stepSingleTick(input: InputState) {
        sim.stepFixed(input, STEP, pendingEvents)
        input.clearOneShots()
        val nextSnap = sim.buildHudSnapshot()
        if (nextSnap != lastSnapshot) {
            lastSnapshot = nextSnap
            hudDirty = true
        }
    }

    fun drainEvents(out: MutableList<SimEvent>) {
        if (pendingEvents.isEmpty()) return
        out.addAll(pendingEvents)
        pendingEvents.clear()
    }

    fun hudSnapshot(): HudSnapshot = lastSnapshot

    fun consumeHudDirty(): Boolean {
        val dirty = hudDirty
        hudDirty = false
        return dirty
    }

    fun refreshHudSnapshot() {
        lastSnapshot = sim.buildHudSnapshot()
        hudDirty = true
    }
}
