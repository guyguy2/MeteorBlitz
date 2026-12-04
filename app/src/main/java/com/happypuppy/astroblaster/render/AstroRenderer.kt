package com.happypuppy.astroblaster.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.astroblaster.input.AstroInputController
import com.happypuppy.astroblaster.sim.AstroSimulation
import com.happypuppy.astroblaster.sim.BossKind
import com.happypuppy.astroblaster.sim.ControlScheme
import com.happypuppy.astroblaster.sim.GameMode
import com.happypuppy.astroblaster.sim.GamePhase
import com.happypuppy.astroblaster.sim.RockMaterial
import com.happypuppy.astroblaster.sim.RockSize
import com.happypuppy.astroblaster.sim.SimEvent
import com.happypuppy.astroblaster.sim.ToroidalMath
import com.happypuppy.astroblaster.sim.WarpEntityKind
import com.happypuppy.astroblaster.ui.GameUiPalette
import com.happypuppy.astroblaster.ui.GameUiPrimitives
import kotlin.math.sin

private class ParticleSlot {
    var active = false
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var life = 0f
    var maxLife = 0.5f
    var radius = 2.5f
    val color = Color(Color.WHITE)
}

private class ExplosionSlot {
    var active = false
    var x = 0f
    var y = 0f
    var life = 0f
    var maxLife = 0.36f
    var scale = 1f
}

private class PopupSlot {
    var active = false
    var x = 0f
    var y = 0f
    var vy = 26f
    var life = 0f
    var maxLife = 0.85f
    var text = ""
    val color = Color(Color.WHITE)
}

class AstroRenderer(
    private val sprites: AstroSprites,
    private val starfield: StarfieldRenderer,
    private val font: BitmapFont,
) {
    private val particles = Array(96) { ParticleSlot() }
    private val explosions = Array(18) { ExplosionSlot() }
    private val popups = Array(24) { PopupSlot() }

    private val layout = GlyphLayout()
    private val tmpColor = Color()
    private val arenaBounds = Rectangle()
    private val scissorRect = Rectangle()

    private var elapsed = 0f
    var trauma = 0f
        private set

    fun triggerTrauma(amount: Float, reducedMotion: Boolean) {
        if (reducedMotion) return
        trauma = (trauma + amount).coerceAtMost(1.0f)
    }

    fun consumeSimEvents(events: List<SimEvent>, reducedMotion: Boolean) {
        for (i in events.indices) {
            when (val ev = events[i]) {
                is SimEvent.AsteroidSplit -> {
                    val scale = when (ev.size) {
                        RockSize.LARGE -> 1.35f
                        RockSize.MEDIUM -> 0.95f
                        RockSize.SMALL -> 0.65f
                    }
                    spawnExplosion(ev.x, ev.y, scale)
                    val sparkCol = when (ev.material) {
                        RockMaterial.CRYO -> GameUiPalette.ACCENT_PRIMARY
                        RockMaterial.FERRITE -> GameUiPalette.ACCENT_WARN
                        RockMaterial.BASALT -> GameUiPalette.TEXT_SECONDARY
                    }
                    spawnBurst(ev.x, ev.y, 8, 120f, sparkCol)
                    triggerTrauma(if (ev.size == RockSize.LARGE) 0.25f else 0.14f, reducedMotion)
                }
                is SimEvent.CryoShatter -> spawnBurst(ev.x, ev.y, 10, 150f, Color.CYAN)
                is SimEvent.FerriteClang -> spawnBurst(ev.x, ev.y, 5, 110f, GameUiPalette.ACCENT_WARN)
                is SimEvent.ShieldBounce -> spawnBurst(ev.x, ev.y, 7, 130f, GameUiPalette.ACCENT_PRIMARY)
                is SimEvent.NovaDetonate -> triggerTrauma(0.65f, reducedMotion)
                is SimEvent.MineExplode -> {
                    spawnExplosion(ev.x, ev.y, 1.15f)
                    triggerTrauma(0.35f, reducedMotion)
                }
                is SimEvent.SaucerDestroyed -> {
                    spawnExplosion(ev.x, ev.y, 1.1f)
                    spawnBurst(ev.x, ev.y, 10, 150f, GameUiPalette.ACCENT_DANGER)
                    triggerTrauma(0.32f, reducedMotion)
                }
                is SimEvent.BossHit -> spawnBurst(ev.x, ev.y, 4, 100f, GameUiPalette.ACCENT_WARN)
                is SimEvent.BossExplode -> {
                    spawnExplosion(ev.x, ev.y, 2.5f)
                    spawnBurst(ev.x, ev.y, 22, 210f, GameUiPalette.ACCENT_WARN)
                    triggerTrauma(0.90f, reducedMotion)
                }
                is SimEvent.PlayerDied -> {
                    spawnExplosion(ev.x, ev.y, 1.6f)
                    spawnBurst(ev.x, ev.y, 16, 175f, GameUiPalette.ACCENT_DANGER)
                    triggerTrauma(0.75f, reducedMotion)
                }
                is SimEvent.ScorePopup -> spawnPopup(ev.x, ev.y, ev.text, ev.colorHex)
                else -> Unit
            }
        }
    }

    fun updateFx(dt: Float, sim: AstroSimulation) {
        elapsed += dt
        starfield.update(dt)
        if (trauma > 0f) {
            trauma = (trauma - dt * 1.9f).coerceAtLeast(0f)
        }

        if (sim.phase == GamePhase.PLAYING && sim.ship.alive && sim.ship.thrusting && sim.ship.hyperspaceVanishTimer <= 0f) {
            val backAngle = sim.ship.angleDeg + 180f
            val px = sim.ship.x + ToroidalMath.cosDeg(backAngle) * 16f
            val py = sim.ship.y + ToroidalMath.sinDeg(backAngle) * 16f
            spawnParticle(
                x = px,
                y = py,
                vx = ToroidalMath.cosDeg(backAngle) * 95f + sim.ship.vx * 0.2f,
                vy = ToroidalMath.sinDeg(backAngle) * 95f + sim.ship.vy * 0.2f,
                maxLife = 0.24f,
                radius = 2.6f,
                color = if (((elapsed * 20f).toInt() % 2) == 0) GameUiPalette.ACCENT_WARN else GameUiPalette.ACCENT_PRIMARY,
            )
        }

        for (i in particles.indices) {
            val p = particles[i]
            if (!p.active) continue
            p.life += dt
            if (p.life >= p.maxLife) {
                p.active = false
            } else {
                p.x = ToroidalMath.wrapX(p.x + p.vx * dt)
                p.y = ToroidalMath.wrapY(p.y + p.vy * dt)
            }
        }

        for (i in explosions.indices) {
            val e = explosions[i]
            if (!e.active) continue
            e.life += dt
            if (e.life >= e.maxLife) {
                e.active = false
            }
        }

        for (i in popups.indices) {
            val p = popups[i]
            if (!p.active) continue
            p.life += dt
            if (p.life >= p.maxLife) {
                p.active = false
            } else {
                p.y += p.vy * dt
            }
        }
    }

    fun computeCameraShakeOffset(reducedMotion: Boolean): Pair<Float, Float> {
        if (reducedMotion || trauma <= 0.01f) return 0f to 0f
        val mag = trauma * trauma * 8.5f
        val sx = sin(elapsed * 53f) * mag
        val sy = sin(elapsed * 67f + 1.1f) * mag
        return sx to sy
    }

    fun renderWorld(
        viewport: Viewport,
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        sim: AstroSimulation,
        input: AstroInputController,
        reducedMotion: Boolean,
        showControls: Boolean,
    ) {
        val leftX = viewport.camera.position.x - viewport.worldWidth * 0.5f
        val bottomY = viewport.camera.position.y - viewport.worldHeight * 0.5f
        val worldW = viewport.worldWidth
        val worldH = viewport.worldHeight

        // 1. Backdrop pass.
        batch.projectionMatrix = viewport.camera.combined
        batch.begin()
        starfield.renderBackdrop(batch, sprites.backdropForSector(sim.sector), leftX, bottomY, worldW, worldH)
        batch.end()

        // 2. Parallax stars & Warp corridor rails.
        shapes.projectionMatrix = viewport.camera.combined
        starfield.renderParallaxStars(shapes, sim.ship.vx, sim.ship.vy, leftX, worldW, reducedMotion)
        if (sim.phase == GamePhase.WARP_TUNNEL) {
            starfield.renderWarpTunnelCorridor(shapes, sim.warpTunnel, leftX, worldW, reducedMotion)
        } else {
            drawArenaBoundaryMarkers(shapes, leftX, worldW)
        }

        // Clip entity pass strictly below HUD bar (y in [0..ARENA_H]).
        arenaBounds.set(leftX, 0f, worldW, ToroidalMath.ARENA_H)
        ScissorStack.calculateScissors(
            viewport.camera,
            viewport.screenX.toFloat(),
            viewport.screenY.toFloat(),
            viewport.screenWidth.toFloat(),
            viewport.screenHeight.toFloat(),
            batch.transformMatrix,
            arenaBounds,
            scissorRect,
        )
        val clipped = ScissorStack.pushScissors(scissorRect)

        // 3. Entity Sprite Pass.
        batch.begin()
        if (sim.phase == GamePhase.WARP_TUNNEL) {
            renderWarpEntities(batch, sim)
        } else {
            renderArenaEntities(batch, sim)
        }
        renderExplosionsAndPopups(batch)
        batch.end()

        // 4. Pooled vector FX, Nova EMP wave, Boss health bar.
        renderVectorFx(shapes, sim)

        if (clipped) {
            ScissorStack.popScissors()
        }

        // 5. Touch controls overlay during active gameplay.
        if (showControls && (sim.phase == GamePhase.PLAYING || sim.phase == GamePhase.WARP_TUNNEL)) {
            renderTouchControls(batch, shapes, input, sim)
        }
    }

    private fun drawArenaBoundaryMarkers(shapes: ShapeRenderer, leftX: Float, worldW: Float) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // Dark subtle wing tint outside the 960 toroidal playfield on ultra-wide displays.
        if (leftX < -1f) {
            val wingW = -leftX
            shapes.color = Color(0.02f, 0.04f, 0.08f, 0.36f)
            shapes.rect(leftX, 0f, wingW, ToroidalMath.ARENA_H)
            shapes.rect(ToroidalMath.ARENA_W, 0f, wingW, ToroidalMath.ARENA_H)
        }
        shapes.end()

        shapes.begin(ShapeRenderer.ShapeType.Line)
        shapes.color = Color(0.13f, 0.83f, 0.93f, 0.24f)
        shapes.line(0f, 0f, 0f, ToroidalMath.ARENA_H)
        shapes.line(ToroidalMath.ARENA_W, 0f, ToroidalMath.ARENA_W, ToroidalMath.ARENA_H)
        // Corner wrap ticks.
        val tick = 18f
        shapes.color = Color(0.13f, 0.83f, 0.93f, 0.55f)
        shapes.line(0f, 2f, tick, 2f)
        shapes.line(ToroidalMath.ARENA_W - tick, 2f, ToroidalMath.ARENA_W, 2f)
        shapes.line(0f, ToroidalMath.ARENA_H - 2f, tick, ToroidalMath.ARENA_H - 2f)
        shapes.line(ToroidalMath.ARENA_W - tick, ToroidalMath.ARENA_H - 2f, ToroidalMath.ARENA_W, ToroidalMath.ARENA_H - 2f)
        shapes.end()
    }

    private fun renderArenaEntities(batch: SpriteBatch, sim: AstroSimulation) {
        // Drops (blink in final 2.5s).
        for (i in sim.drops.indices) {
            val d = sim.drops[i]
            if (d.ttl < 2.5f && ((elapsed * 10f).toInt() % 2 == 0)) continue
            drawToroidalSprite(batch, sprites.dropTexture(d.type), d.x, d.y, 32f, 32f, 0f)
        }

        // Asteroids.
        for (i in sim.asteroids.indices) {
            val a = sim.asteroids[i]
            val tex = sprites.rockTexture(a.material, a.size)
            val drawSize = a.radius * 2.25f
            if (a.hitFlashTimer > 0f) {
                batch.setColor(1.0f, 0.78f, 0.48f, 1.0f)
            } else {
                batch.setColor(Color.WHITE)
            }
            drawToroidalSprite(batch, tex, a.x, a.y, drawSize, drawSize, a.angleDeg)
        }
        batch.setColor(Color.WHITE)

        // Raiders.
        for (i in sim.raiders.indices) {
            val r = sim.raiders[i]
            val tex = sprites.raiderTexture(r.kind)
            val sz = r.radius * 2.4f
            if (r.hitFlashTimer > 0f) {
                batch.setColor(1.0f, 0.65f, 0.65f, 1.0f)
            } else {
                batch.setColor(Color.WHITE)
            }
            drawToroidalSprite(batch, tex, r.x, r.y, sz, sz, r.angleDeg)
        }
        batch.setColor(Color.WHITE)

        // Boss + Turrets + Pylons.
        sim.boss?.let { b ->
            val tex = sprites.bossTexture(b.kind)
            val bossDraw = 152f
            if (b.hitFlashTimer > 0f) {
                batch.setColor(1.0f, 0.72f, 0.60f, 1.0f)
            } else {
                batch.setColor(Color.WHITE)
            }
            val rot = if (b.kind == BossKind.CRYO_PRISM_CORE) b.angleDeg else 0f
            drawCenteredSprite(batch, tex, b.x, b.y, bossDraw, bossDraw, rot)
            batch.setColor(Color.WHITE)

            for (t in b.turrets) {
                if (t.hp <= 0) continue
                if (t.hitFlashTimer > 0f) batch.setColor(1f, 0.7f, 0.5f, 1f) else batch.setColor(Color.WHITE)
                drawCenteredSprite(batch, sprites.hunterCluster, b.x + t.offsetX, b.y + t.offsetY, 32f, 32f, 0f)
            }
            for (pylon in b.pylons) {
                if (pylon.hp <= 0) continue
                val px = b.x + ToroidalMath.cosDeg(pylon.orbitAngleDeg) * pylon.orbitRadius
                val py = b.y + ToroidalMath.sinDeg(pylon.orbitAngleDeg) * pylon.orbitRadius
                if (pylon.hitFlashTimer > 0f) batch.setColor(1f, 0.7f, 0.5f, 1f) else batch.setColor(Color.WHITE)
                drawCenteredSprite(batch, sprites.warpCrystalPod, px, py, 32f, 32f, pylon.orbitAngleDeg)
            }
            if (b.shieldActive) {
                batch.setColor(0.55f, 0.92f, 1.0f, 0.55f)
                drawCenteredSprite(batch, sprites.shieldHex, b.x, b.y, 148f, 148f, elapsed * 45f)
            }
            batch.setColor(Color.WHITE)
        }

        // Projectiles.
        for (i in sim.projectiles.indices) {
            val p = sim.projectiles[i]
            val tex = when {
                !p.fromPlayer -> sprites.shotEnemy
                p.isPlasma -> sprites.shotPlasma
                else -> sprites.shotPulse
            }
            val w = if (p.isPlasma) 30f else if (p.fromPlayer) 24f else 18f
            val h = if (p.isPlasma) 24f else if (p.fromPlayer) 14f else 18f
            drawToroidalSprite(batch, tex, p.x, p.y, w, h, p.angleDeg)
        }

        // Player Ship + Shield.
        val ship = sim.ship
        if (ship.alive && ship.hyperspaceVanishTimer <= 0f) {
            val blinkDim = ship.invulnTimer > 0f && ((elapsed * 16f).toInt() % 2 == 0)
            val shipTex = when {
                !ship.thrusting -> sprites.shipIdle
                ((elapsed * 18f).toInt() % 2 == 0) -> sprites.shipThrust1
                else -> sprites.shipThrust2
            }
            if (blinkDim) {
                batch.setColor(0.55f, 0.92f, 1.0f, 0.45f)
            } else {
                batch.setColor(Color.WHITE)
            }
            drawToroidalSprite(batch, shipTex, ship.x, ship.y, 48f, 48f, ship.angleDeg)
            batch.setColor(Color.WHITE)
            if (ship.shieldActive) {
                batch.setColor(0.65f, 0.96f, 1.0f, 0.78f)
                drawToroidalSprite(batch, sprites.shieldHex, ship.x, ship.y, 76f, 76f, elapsed * 35f)
                batch.setColor(Color.WHITE)
            }
        }
    }

    private fun renderWarpEntities(batch: SpriteBatch, sim: AstroSimulation) {
        for (i in sim.warpTunnel.entities.indices) {
            val e = sim.warpTunnel.entities[i]
            when (e.kind) {
                WarpEntityKind.CRYSTAL_POD -> {
                    drawCenteredSprite(batch, sprites.warpCrystalPod, e.x, e.y, 44f, 44f, elapsed * 50f)
                }
                WarpEntityKind.BONUS_CORE -> {
                    drawCenteredSprite(batch, sprites.dropGem, e.x, e.y, 38f, 38f, 0f)
                }
                WarpEntityKind.BARRIER_GATE -> Unit // Drawn crisply in vector pass
            }
        }
        for (i in sim.projectiles.indices) {
            val p = sim.projectiles[i]
            drawCenteredSprite(batch, sprites.shotPulse, p.x, p.y, 24f, 14f, p.angleDeg)
        }
        val ship = sim.ship
        if (ship.warpHitFlashTimer > 0f) {
            batch.setColor(1f, 0.55f, 0.55f, 0.85f)
        }
        val shipTex = if (((elapsed * 18f).toInt() % 2 == 0)) sprites.shipThrust1 else sprites.shipThrust2
        drawCenteredSprite(batch, shipTex, ship.x, ship.y, 48f, 48f, ship.angleDeg)
        batch.setColor(Color.WHITE)
    }

    private fun renderExplosionsAndPopups(batch: SpriteBatch) {
        for (i in explosions.indices) {
            val e = explosions[i]
            if (!e.active) continue
            val t = (e.life / e.maxLife).coerceIn(0f, 0.99f)
            val frame = (t * 3f).toInt()
            val sz = 56f * e.scale
            batch.setColor(1f, 1f, 1f, (1f - t * 0.45f))
            drawToroidalSprite(batch, sprites.explosionTexture(frame), e.x, e.y, sz, sz, 0f)
        }
        batch.setColor(Color.WHITE)

        for (i in popups.indices) {
            val p = popups[i]
            if (!p.active) continue
            val alpha = (1f - (p.life / p.maxLife)).coerceIn(0f, 1f)
            tmpColor.set(p.color.r, p.color.g, p.color.b, alpha)
            GameUiPrimitives.drawCenteredText(batch, font, layout, p.text, p.x, p.y, 0.72f, tmpColor)
        }
    }

    private fun renderVectorFx(shapes: ShapeRenderer, sim: AstroSimulation) {
        GameUiPrimitives.enableAlphaBlend()

        if (sim.phase == GamePhase.WARP_TUNNEL) {
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            for (i in sim.warpTunnel.entities.indices) {
                val e = sim.warpTunnel.entities[i]
                if (e.kind == WarpEntityKind.BARRIER_GATE) {
                    GameUiPrimitives.drawRoundedRectFilled(
                        shapes,
                        e.x - e.width * 0.5f,
                        e.y - e.height * 0.5f,
                        e.width,
                        e.height,
                        6f,
                        GameUiPalette.ACCENT_DANGER,
                    )
                    GameUiPrimitives.drawRoundedRectFilled(
                        shapes,
                        e.x - e.width * 0.5f + 4f,
                        e.y - e.height * 0.5f + 4f,
                        e.width - 8f,
                        e.height - 8f,
                        4f,
                        GameUiPalette.ACCENT_WARN,
                    )
                }
            }
            shapes.end()
        }

        // Particles.
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in particles.indices) {
            val p = particles[i]
            if (!p.active) continue
            val alpha = (1f - p.life / p.maxLife).coerceIn(0f, 1f)
            tmpColor.set(p.color.r, p.color.g, p.color.b, alpha)
            shapes.color = tmpColor
            shapes.circle(p.x, p.y, p.radius, 8)
        }

        // Boss health bar inside arena top.
        sim.boss?.let { b ->
            val barW = 280f
            val barH = 12f
            val bx = ToroidalMath.ARENA_W * 0.5f - barW * 0.5f
            val by = ToroidalMath.ARENA_H - 22f
            GameUiPrimitives.drawRoundedRectFilled(shapes, bx - 2f, by - 2f, barW + 4f, barH + 4f, 6f, GameUiPalette.SURFACE_HUD)
            val fill = (b.hp.toFloat() / b.maxHp.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            GameUiPrimitives.drawRoundedRectFilled(shapes, bx, by, barW * fill, barH, 4f, GameUiPalette.ACCENT_DANGER)
        }
        shapes.end()

        // Nova EMP ring.
        if (sim.novaWave.active) {
            val alpha = (1f - sim.novaWave.elapsed / sim.novaWave.duration).coerceIn(0f, 1f)
            shapes.begin(ShapeRenderer.ShapeType.Line)
            shapes.color = Color(0.13f, 0.83f, 0.93f, alpha)
            shapes.circle(sim.novaWave.x, sim.novaWave.y, sim.novaWave.radius, 48)
            shapes.color = Color(0.96f, 0.62f, 0.04f, alpha * 0.85f)
            shapes.circle(sim.novaWave.x, sim.novaWave.y, sim.novaWave.radius * 0.88f, 48)
            shapes.end()
        }
    }

    private fun renderTouchControls(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        input: AstroInputController,
        sim: AstroSimulation,
    ) {
        input.updateLayoutBounds()
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        if (input.currentScheme == ControlScheme.TWIN_THRUST) {
            // Left virtual stick ring & knob.
            shapes.color = Color(0.11f, 0.16f, 0.28f, 0.42f)
            shapes.circle(input.stickAnchorX, input.stickAnchorY, input.stickRadius, 28)
            shapes.color = Color(0.13f, 0.83f, 0.93f, if (input.stickPointerId != -1) 0.58f else 0.30f)
            shapes.circle(input.stickKnobX, input.stickKnobY, 24f, 22)
        } else {
            // Classic Rotate Left / Rotate Right + Thrust button.
            GameUiPrimitives.drawButtonFilled(
                shapes,
                input.rotLeftRect,
                Color(0.11f, 0.16f, 0.28f, if (input.simInput.rotateLeft) 0.78f else 0.48f),
                GameUiPalette.BORDER_SUBTLE,
                12f,
            )
            GameUiPrimitives.drawButtonFilled(
                shapes,
                input.rotRightRect,
                Color(0.11f, 0.16f, 0.28f, if (input.simInput.rotateRight) 0.78f else 0.48f),
                GameUiPalette.BORDER_SUBTLE,
                12f,
            )
            shapes.color = Color(0.96f, 0.62f, 0.04f, if (input.simInput.thrustHeld) 0.65f else 0.32f)
            shapes.circle(input.classicThrustBtn.cx, input.classicThrustBtn.cy, input.classicThrustBtn.radius, 24)
        }

        // Fire button.
        shapes.color = Color(0.13f, 0.83f, 0.93f, if (input.simInput.fireHeld) 0.66f else 0.34f)
        shapes.circle(input.fireBtn.cx, input.fireBtn.cy, input.fireBtn.radius, 26)

        // Utility button (Shield or Hyperspace).
        val utilColor = if (sim.mode == GameMode.CLASSIC_1979) {
            Color(0.20f, 0.83f, 0.60f, if (sim.ship.hyperspaceCooldown <= 0f) 0.38f else 0.16f)
        } else {
            Color(0.20f, 0.83f, 0.60f, if (sim.ship.shieldActive) 0.68f else 0.34f)
        }
        shapes.color = utilColor
        shapes.circle(input.utilityBtn.cx, input.utilityBtn.cy, input.utilityBtn.radius, 24)

        // Nova button (only when charges > 0 in Super Blaster).
        if (sim.mode == GameMode.SUPER_BLASTER && sim.ship.novaBombs > 0) {
            shapes.color = Color(0.96f, 0.62f, 0.04f, 0.45f)
            shapes.circle(input.novaBtn.cx, input.novaBtn.cy, input.novaBtn.radius, 22)
        }
        shapes.end()

        // crisp outline rings + labels.
        batch.begin()
        val labelColor = Color(0.97f, 0.98f, 0.99f, 0.88f)
        if (input.currentScheme == ControlScheme.CLASSIC_BUTTONS) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "<", input.rotLeftRect.x + input.rotLeftRect.w * 0.5f, input.rotLeftRect.y + input.rotLeftRect.h * 0.5f, 1.0f, labelColor)
            GameUiPrimitives.drawCenteredText(batch, font, layout, ">", input.rotRightRect.x + input.rotRightRect.w * 0.5f, input.rotRightRect.y + input.rotRightRect.h * 0.5f, 1.0f, labelColor)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "THR", input.classicThrustBtn.cx, input.classicThrustBtn.cy, 0.68f, labelColor)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "FIRE", input.fireBtn.cx, input.fireBtn.cy, 0.72f, labelColor)
        val utilLabel = if (sim.mode == GameMode.CLASSIC_1979) "HYP" else "SHD"
        GameUiPrimitives.drawCenteredText(batch, font, layout, utilLabel, input.utilityBtn.cx, input.utilityBtn.cy, 0.66f, labelColor)
        if (sim.mode == GameMode.SUPER_BLASTER && sim.ship.novaBombs > 0) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "NOVA", input.novaBtn.cx, input.novaBtn.cy, 0.58f, labelColor)
        }
        batch.end()
    }

    private fun drawToroidalSprite(
        batch: SpriteBatch,
        tex: Texture,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        angleDeg: Float,
    ) {
        val margin = maxOf(w, h) * 0.6f
        val xOffsets = when {
            x < margin -> floatArrayOf(0f, ToroidalMath.ARENA_W)
            x > ToroidalMath.ARENA_W - margin -> floatArrayOf(0f, -ToroidalMath.ARENA_W)
            else -> floatArrayOf(0f)
        }
        val yOffsets = when {
            y < margin -> floatArrayOf(0f, ToroidalMath.ARENA_H)
            y > ToroidalMath.ARENA_H - margin -> floatArrayOf(0f, -ToroidalMath.ARENA_H)
            else -> floatArrayOf(0f)
        }
        for (ox in xOffsets) {
            for (oy in yOffsets) {
                drawCenteredSprite(batch, tex, x + ox, y + oy, w, h, angleDeg)
            }
        }
    }

    private fun drawCenteredSprite(
        batch: SpriteBatch,
        tex: Texture,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        angleDeg: Float,
    ) {
        val aspect = tex.width.toFloat() / tex.height.toFloat().coerceAtLeast(1f)
        val drawW = h * aspect
        val drawH = h
        val ox = drawW * 0.5f
        val oy = drawH * 0.5f
        batch.draw(
            tex,
            x - ox,
            y - oy,
            ox,
            oy,
            drawW,
            drawH,
            1f,
            1f,
            angleDeg,
            0,
            0,
            tex.width,
            tex.height,
            false,
            false,
        )
    }

    private fun spawnExplosion(x: Float, y: Float, scale: Float) {
        for (i in explosions.indices) {
            val e = explosions[i]
            if (!e.active) {
                e.active = true
                e.x = x
                e.y = y
                e.life = 0f
                e.maxLife = 0.36f
                e.scale = scale
                return
            }
        }
    }

    private fun spawnBurst(x: Float, y: Float, count: Int, speed: Float, color: Color) {
        repeat(count) { idx ->
            val deg = (360f / count) * idx + (idx * 17f)
            spawnParticle(
                x = x,
                y = y,
                vx = ToroidalMath.cosDeg(deg) * speed,
                vy = ToroidalMath.sinDeg(deg) * speed,
                maxLife = 0.38f,
                radius = 2.6f,
                color = color,
            )
        }
    }

    private fun spawnParticle(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        maxLife: Float,
        radius: Float,
        color: Color,
    ) {
        for (i in particles.indices) {
            val p = particles[i]
            if (!p.active) {
                p.active = true
                p.x = x
                p.y = y
                p.vx = vx
                p.vy = vy
                p.life = 0f
                p.maxLife = maxLife
                p.radius = radius
                p.color.set(color)
                return
            }
        }
    }

    private fun spawnPopup(x: Float, y: Float, text: String, colorHex: String) {
        for (i in popups.indices) {
            val p = popups[i]
            if (!p.active) {
                p.active = true
                p.x = x
                p.y = y.coerceIn(28f, ToroidalMath.ARENA_H - 24f)
                p.life = 0f
                p.maxLife = 0.85f
                p.text = text
                p.color.set(Color.valueOf(colorHex.removePrefix("#")))
                return
            }
        }
    }
}
