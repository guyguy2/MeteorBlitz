package com.happypuppy.meteorblitz.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.meteorblitz.input.AstroInputController
import com.happypuppy.meteorblitz.sim.AstroSimulation
import com.happypuppy.meteorblitz.sim.BossKind
import com.happypuppy.meteorblitz.sim.ControlScheme
import com.happypuppy.meteorblitz.sim.GameMode
import com.happypuppy.meteorblitz.sim.GamePhase
import com.happypuppy.meteorblitz.sim.RockMaterial
import com.happypuppy.meteorblitz.sim.RockSize
import com.happypuppy.meteorblitz.sim.SimEvent
import com.happypuppy.meteorblitz.sim.ToroidalMath
import com.happypuppy.meteorblitz.sim.WarpEntityKind
import com.happypuppy.meteorblitz.ui.ActionButtonIconSpec
import com.happypuppy.meteorblitz.ui.AstroLayoutMath
import com.happypuppy.meteorblitz.ui.AstroUiIcons
import com.happypuppy.meteorblitz.ui.GameUiPalette
import com.happypuppy.meteorblitz.ui.GameUiPrimitives
import com.happypuppy.meteorblitz.ui.RgbaColor
import com.happypuppy.meteorblitz.ui.UtilityButtonGlyph
import kotlin.math.PI
import kotlin.math.cos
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
    private val tmpColor2 = Color()
    private val arenaBounds = Rectangle()
    private val scissorRect = Rectangle()
    private var cachedNovaCount = -1
    private var cachedNovaCountText = "1"

    private var elapsed = 0f
    var trauma = 0f
        private set
    var shakeOffsetX = 0f
        private set
    var shakeOffsetY = 0f
        private set

    fun clearFx() {
        for (i in particles.indices) particles[i].active = false
        for (i in explosions.indices) explosions[i].active = false
        for (i in popups.indices) popups[i].active = false
        trauma = 0f
        shakeOffsetX = 0f
        shakeOffsetY = 0f
    }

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

    fun updateCameraShake(reducedMotion: Boolean, frozen: Boolean) {
        shakeOffsetX = AstroLayoutMath.computeShakeX(trauma, elapsed, reducedMotion, frozen)
        shakeOffsetY = AstroLayoutMath.computeShakeY(trauma, elapsed, reducedMotion, frozen)
    }

    fun renderWorld(
        viewport: Viewport,
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        sim: AstroSimulation,
        reducedMotion: Boolean,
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
    }

    private fun drawArenaBoundaryMarkers(shapes: ShapeRenderer, leftX: Float, worldW: Float) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // Dark subtle wing tint outside the 960 toroidal playfield on ultra-wide displays.
        if (leftX < -1f) {
            val wingW = -leftX
            tmpColor.set(0.02f, 0.04f, 0.08f, 0.36f)
            shapes.color = tmpColor
            shapes.rect(leftX, 0f, wingW, ToroidalMath.ARENA_H)
            shapes.rect(ToroidalMath.ARENA_W, 0f, wingW, ToroidalMath.ARENA_H)
        }
        shapes.end()

        shapes.begin(ShapeRenderer.ShapeType.Line)
        tmpColor.set(0.13f, 0.83f, 0.93f, 0.24f)
        shapes.color = tmpColor
        shapes.line(0f, 0f, 0f, ToroidalMath.ARENA_H)
        shapes.line(ToroidalMath.ARENA_W, 0f, ToroidalMath.ARENA_W, ToroidalMath.ARENA_H)
        // Corner wrap ticks.
        val tick = 18f
        tmpColor.set(0.13f, 0.83f, 0.93f, 0.55f)
        shapes.color = tmpColor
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
            tmpColor.set(0.13f, 0.83f, 0.93f, alpha)
            shapes.color = tmpColor
            shapes.circle(sim.novaWave.x, sim.novaWave.y, sim.novaWave.radius, 48)
            tmpColor.set(0.96f, 0.62f, 0.04f, alpha * 0.85f)
            shapes.color = tmpColor
            shapes.circle(sim.novaWave.x, sim.novaWave.y, sim.novaWave.radius * 0.88f, 48)
            shapes.end()
        }
    }

    fun renderTouchControls(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        input: AstroInputController,
        sim: AstroSimulation,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        if (input.currentScheme == ControlScheme.TWIN_THRUST) {
            // Left virtual stick ring & knob.
            shapes.color = tmpColor.set(0.11f, 0.16f, 0.28f, 0.42f)
            shapes.circle(input.stickAnchorX, input.stickAnchorY, input.stickRadius, 28)
            shapes.color = tmpColor.set(0.13f, 0.83f, 0.93f, if (input.stickPointerId != -1) 0.58f else 0.30f)
            shapes.circle(input.stickKnobX, input.stickKnobY, 24f, 22)
        } else {
            // Classic Rotate Left / Rotate Right + Thrust button (vector arrows & thruster flame).
            GameUiPrimitives.drawButtonFilled(
                shapes,
                input.rotLeftRect,
                tmpColor.set(0.11f, 0.16f, 0.28f, if (input.simInput.rotateLeft) 0.78f else 0.48f),
                GameUiPalette.BORDER_SUBTLE,
                12f,
            )
            AstroUiIcons.drawLeftArrowIcon(
                shapes = shapes,
                cx = input.rotLeftRect.x + input.rotLeftRect.w * 0.5f,
                cy = input.rotLeftRect.y + input.rotLeftRect.h * 0.5f,
                color = if (input.simInput.rotateLeft) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_PRIMARY,
                scale = 1.0f,
            )
            GameUiPrimitives.drawButtonFilled(
                shapes,
                input.rotRightRect,
                tmpColor.set(0.11f, 0.16f, 0.28f, if (input.simInput.rotateRight) 0.78f else 0.48f),
                GameUiPalette.BORDER_SUBTLE,
                12f,
            )
            AstroUiIcons.drawRightArrowIcon(
                shapes = shapes,
                cx = input.rotRightRect.x + input.rotRightRect.w * 0.5f,
                cy = input.rotRightRect.y + input.rotRightRect.h * 0.5f,
                color = if (input.simInput.rotateRight) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_PRIMARY,
                scale = 1.0f,
            )
            shapes.color = tmpColor.set(0.96f, 0.62f, 0.04f, if (input.simInput.thrustHeld) 0.65f else 0.32f)
            shapes.circle(input.classicThrustBtn.cx, input.classicThrustBtn.cy, input.classicThrustBtn.radius, 24)
            shapes.color = tmpColor.set(0.96f, 0.62f, 0.04f, if (input.simInput.thrustHeld) 0.96f else 0.72f)
            drawRingArc(
                shapes,
                input.classicThrustBtn.cx,
                input.classicThrustBtn.cy,
                input.classicThrustBtn.radius - ActionButtonIconSpec.BUTTON_RIM_THICKNESS,
                input.classicThrustBtn.radius,
                1f,
            )
            AstroUiIcons.drawThrusterIcon(
                shapes = shapes,
                cx = input.classicThrustBtn.cx,
                cy = input.classicThrustBtn.cy,
                outerColor = GameUiPalette.TEXT_PRIMARY,
                coreColor = GameUiPalette.ACCENT_WARN,
                scale = 1.08f,
            )
        }

        // Fire button with high-contrast crosshair / reticle icon.
        val fireVisual = ActionButtonIconSpec.resolveFireVisual(input.simInput.fireHeld)
        setShapeColor(shapes, fireVisual.fill)
        shapes.circle(input.fireBtn.cx, input.fireBtn.cy, input.fireBtn.radius, 32)
        setShapeColor(shapes, fireVisual.rim)
        drawRingArc(
            shapes,
            input.fireBtn.cx,
            input.fireBtn.cy,
            input.fireBtn.radius - ActionButtonIconSpec.BUTTON_RIM_THICKNESS,
            input.fireBtn.radius,
            1f,
        )
        drawFireReticleIcon(shapes, input.fireBtn.cx, input.fireBtn.cy, fireVisual.iconScale, fireVisual.icon, fireVisual.core)

        // Utility button (Shield icon in Super Blitz, Hyperspace portal icon with cooldown arc in Classic 1979).
        val utilGlyph = ActionButtonIconSpec.utilityGlyphFor(sim.mode)
        if (utilGlyph == UtilityButtonGlyph.HYPERSPACE_ICON) {
            val hypVisual = ActionButtonIconSpec.resolveHyperspaceVisual(sim.ship.hyperspaceCooldown)
            val readyFraction = ActionButtonIconSpec.hyperspaceReadyFraction(sim.ship.hyperspaceCooldown)
            val rimInner = input.utilityBtn.radius - ActionButtonIconSpec.BUTTON_RIM_THICKNESS
            setShapeColor(shapes, hypVisual.fill)
            shapes.circle(input.utilityBtn.cx, input.utilityBtn.cy, input.utilityBtn.radius, 28)
            setShapeColor(shapes, hypVisual.rimTrack)
            drawRingArc(shapes, input.utilityBtn.cx, input.utilityBtn.cy, rimInner, input.utilityBtn.radius, 1f)
            if (readyFraction > 0.005f) {
                setShapeColor(shapes, hypVisual.rimArc)
                drawRingArc(shapes, input.utilityBtn.cx, input.utilityBtn.cy, rimInner, input.utilityBtn.radius, readyFraction)
            }
            tmpColor.set(hypVisual.iconOuter.r, hypVisual.iconOuter.g, hypVisual.iconOuter.b, hypVisual.iconOuter.a)
            tmpColor2.set(hypVisual.iconInner.r, hypVisual.iconInner.g, hypVisual.iconInner.b, hypVisual.iconInner.a)
            AstroUiIcons.drawHyperspaceIcon(
                shapes = shapes,
                cx = input.utilityBtn.cx,
                cy = input.utilityBtn.cy,
                outerColor = tmpColor,
                coreColor = tmpColor2,
                scale = hypVisual.iconScale,
            )
        } else {
            val shieldVisual = ActionButtonIconSpec.resolveShieldVisual(
                shieldActive = sim.ship.shieldActive,
                shieldHeld = input.simInput.shieldHeld,
                shieldEnergy = sim.ship.shieldEnergy,
                shieldLockedOut = sim.ship.shieldLockedOut,
            )
            val energyFraction = ActionButtonIconSpec.shieldEnergyFraction(sim.ship.shieldEnergy)
            val rimInner = input.utilityBtn.radius - ActionButtonIconSpec.BUTTON_RIM_THICKNESS
            setShapeColor(shapes, shieldVisual.fill)
            shapes.circle(input.utilityBtn.cx, input.utilityBtn.cy, input.utilityBtn.radius, 28)
            setShapeColor(shapes, shieldVisual.rimTrack)
            drawRingArc(shapes, input.utilityBtn.cx, input.utilityBtn.cy, rimInner, input.utilityBtn.radius, 1f)
            if (energyFraction > 0.005f) {
                setShapeColor(shapes, shieldVisual.rimArc)
                drawRingArc(shapes, input.utilityBtn.cx, input.utilityBtn.cy, rimInner, input.utilityBtn.radius, energyFraction)
            }
            drawShieldCrestIcon(
                shapes = shapes,
                cx = input.utilityBtn.cx,
                cy = input.utilityBtn.cy,
                scale = shieldVisual.iconScale,
                outerColor = shieldVisual.iconOuter,
                innerColor = shieldVisual.iconInner,
                coreColor = shieldVisual.iconCore,
                showSlash = shieldVisual.showLockoutSlash,
                slashColor = shieldVisual.slashColor,
            )
        }

        // Nova button (only when charges > 0 in Super Blitz) with centered starburst EMP icon + compact count badge.
        val showNova = sim.mode == GameMode.SUPER_BLASTER && sim.ship.novaBombs > 0
        val novaBadgeX = input.novaBtn.cx + 20.5f
        val novaBadgeY = input.novaBtn.cy + 20.5f
        if (showNova) {
            shapes.color = tmpColor.set(0.96f, 0.62f, 0.04f, 0.45f)
            shapes.circle(input.novaBtn.cx, input.novaBtn.cy, input.novaBtn.radius, 22)
            shapes.color = tmpColor.set(0.96f, 0.62f, 0.04f, 0.88f)
            drawRingArc(
                shapes,
                input.novaBtn.cx,
                input.novaBtn.cy,
                input.novaBtn.radius - ActionButtonIconSpec.BUTTON_RIM_THICKNESS,
                input.novaBtn.radius,
                1f,
            )
            AstroUiIcons.drawNovaStarburstIcon(
                shapes = shapes,
                cx = input.novaBtn.cx,
                cy = input.novaBtn.cy,
                outerColor = GameUiPalette.TEXT_PRIMARY,
                coreColor = GameUiPalette.ACCENT_WARN,
                scale = 1.04f,
            )
            // Compact numeric charge count badge at top-right rim.
            shapes.color = GameUiPalette.ACCENT_WARN
            shapes.circle(novaBadgeX, novaBadgeY, 11.0f, 16)
            shapes.color = GameUiPalette.BG_CANVAS
            shapes.circle(novaBadgeX, novaBadgeY, 9.2f, 16)
        }
        shapes.end()

        // Numeric charge badge for Nova EMP (zero text words on gameplay action buttons).
        if (showNova) {
            if (sim.ship.novaBombs != cachedNovaCount) {
                cachedNovaCount = sim.ship.novaBombs
                cachedNovaCountText = sim.ship.novaBombs.toString()
            }
            batch.begin()
            val labelColor = tmpColor.set(0.97f, 0.98f, 0.99f, 0.96f)
            GameUiPrimitives.drawCenteredText(batch, font, layout, cachedNovaCountText, novaBadgeX, novaBadgeY, 0.44f, labelColor)
            batch.end()
        }
    }

    private fun setShapeColor(shapes: ShapeRenderer, rgba: RgbaColor) {
        shapes.color = tmpColor.set(rgba.r, rgba.g, rgba.b, rgba.a)
    }

    private fun drawFireReticleIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        scale: Float,
        iconColor: RgbaColor,
        coreColor: RgbaColor,
    ) {
        setShapeColor(shapes, iconColor)
        drawRingArc(
            shapes,
            cx,
            cy,
            ActionButtonIconSpec.FIRE_RING_INNER_RADIUS * scale,
            ActionButtonIconSpec.FIRE_RING_OUTER_RADIUS * scale,
            1f,
        )

        val inner = ActionButtonIconSpec.FIRE_TICK_INNER_OFFSET * scale
        val outer = ActionButtonIconSpec.FIRE_TICK_OUTER_OFFSET * scale
        val len = outer - inner
        val thick = ActionButtonIconSpec.FIRE_TICK_THICKNESS * scale
        val halfThick = thick * 0.5f

        // North, South, East, West reticle ticks with smooth rounded end caps.
        shapes.rect(cx - halfThick, cy + inner, thick, len)
        shapes.circle(cx, cy + outer, halfThick, 10)
        shapes.circle(cx, cy + inner, halfThick, 10)

        shapes.rect(cx - halfThick, cy - outer, thick, len)
        shapes.circle(cx, cy - outer, halfThick, 10)
        shapes.circle(cx, cy - inner, halfThick, 10)

        shapes.rect(cx + inner, cy - halfThick, len, thick)
        shapes.circle(cx + outer, cy, halfThick, 10)
        shapes.circle(cx + inner, cy, halfThick, 10)

        shapes.rect(cx - outer, cy - halfThick, len, thick)
        shapes.circle(cx - outer, cy, halfThick, 10)
        shapes.circle(cx - inner, cy, halfThick, 10)

        setShapeColor(shapes, coreColor)
        shapes.circle(cx, cy, ActionButtonIconSpec.FIRE_CENTER_DOT_RADIUS * scale, 16)
    }

    private fun drawShieldCrestIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        scale: Float,
        outerColor: RgbaColor,
        innerColor: RgbaColor,
        coreColor: RgbaColor,
        showSlash: Boolean,
        slashColor: RgbaColor,
    ) {
        setShapeColor(shapes, outerColor)
        drawConvexPolygonFan(shapes, cx, cy, ActionButtonIconSpec.SHIELD_OUTER_X, ActionButtonIconSpec.SHIELD_OUTER_Y, scale)

        setShapeColor(shapes, innerColor)
        drawConvexPolygonFan(
            shapes,
            cx,
            cy,
            ActionButtonIconSpec.SHIELD_OUTER_X,
            ActionButtonIconSpec.SHIELD_OUTER_Y,
            scale * ActionButtonIconSpec.SHIELD_INNER_SCALE,
        )

        setShapeColor(shapes, coreColor)
        drawConvexPolygonFan(shapes, cx, cy, ActionButtonIconSpec.SHIELD_CORE_X, ActionButtonIconSpec.SHIELD_CORE_Y, scale)

        if (showSlash) {
            setShapeColor(shapes, slashColor)
            val hx = ActionButtonIconSpec.SHIELD_SLASH_HALF_X * scale
            val hy = ActionButtonIconSpec.SHIELD_SLASH_HALF_Y * scale
            val thickness = ActionButtonIconSpec.SHIELD_SLASH_THICKNESS * scale
            shapes.rectLine(cx - hx, cy - hy, cx + hx, cy + hy, thickness)
            shapes.circle(cx - hx, cy - hy, thickness * 0.5f, 10)
            shapes.circle(cx + hx, cy + hy, thickness * 0.5f, 10)
        }
    }

    private fun drawConvexPolygonFan(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        xs: FloatArray,
        ys: FloatArray,
        scale: Float,
    ) {
        val count = xs.size
        for (i in 0 until count) {
            val next = if (i + 1 < count) i + 1 else 0
            shapes.triangle(
                cx,
                cy,
                cx + xs[i] * scale,
                cy + ys[i] * scale,
                cx + xs[next] * scale,
                cy + ys[next] * scale,
            )
        }
    }

    private fun drawRingArc(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        innerR: Float,
        outerR: Float,
        fraction: Float,
    ) {
        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped <= 0f) return
        val segments = ActionButtonIconSpec.RING_SEGMENTS
        val cosTable = ActionButtonIconSpec.UNIT_COS
        val sinTable = ActionButtonIconSpec.UNIT_SIN
        val total = clamped * segments
        val fullSegs = total.toInt().coerceAtMost(segments)

        for (i in 0 until fullSegs) {
            val c0 = cosTable[i]
            val s0 = sinTable[i]
            val c1 = cosTable[i + 1]
            val s1 = sinTable[i + 1]
            val ix0 = cx + c0 * innerR
            val iy0 = cy + s0 * innerR
            val ox0 = cx + c0 * outerR
            val oy0 = cy + s0 * outerR
            val ix1 = cx + c1 * innerR
            val iy1 = cy + s1 * innerR
            val ox1 = cx + c1 * outerR
            val oy1 = cy + s1 * outerR
            shapes.triangle(ix0, iy0, ox0, oy0, ox1, oy1)
            shapes.triangle(ix0, iy0, ox1, oy1, ix1, iy1)
        }

        val rem = total - fullSegs
        if (fullSegs < segments && rem > 0.001f) {
            val c0 = cosTable[fullSegs]
            val s0 = sinTable[fullSegs]
            val endAngle = (PI * 0.5) - (2.0 * PI * clamped.toDouble())
            val c1 = cos(endAngle).toFloat()
            val s1 = sin(endAngle).toFloat()
            val ix0 = cx + c0 * innerR
            val iy0 = cy + s0 * innerR
            val ox0 = cx + c0 * outerR
            val oy0 = cy + s0 * outerR
            val ix1 = cx + c1 * innerR
            val iy1 = cy + s1 * innerR
            val ox1 = cx + c1 * outerR
            val oy1 = cy + s1 * outerR
            shapes.triangle(ix0, iy0, ox0, oy0, ox1, oy1)
            shapes.triangle(ix0, iy0, ox1, oy1, ix1, iy1)
        }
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
        val margin = AstroLayoutMath.toroidalWrapMargin(tex.width, tex.height, h)
        val ox2 = when {
            x < margin -> ToroidalMath.ARENA_W
            x > ToroidalMath.ARENA_W - margin -> -ToroidalMath.ARENA_W
            else -> 0f
        }
        val oy2 = when {
            y < margin -> ToroidalMath.ARENA_H
            y > ToroidalMath.ARENA_H - margin -> -ToroidalMath.ARENA_H
            else -> 0f
        }
        drawCenteredSprite(batch, tex, x, y, w, h, angleDeg)
        if (ox2 != 0f) {
            drawCenteredSprite(batch, tex, x + ox2, y, w, h, angleDeg)
        }
        if (oy2 != 0f) {
            drawCenteredSprite(batch, tex, x, y + oy2, w, h, angleDeg)
            if (ox2 != 0f) {
                drawCenteredSprite(batch, tex, x + ox2, y + oy2, w, h, angleDeg)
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
                setHexColor(p.color, colorHex)
                return
            }
        }
    }

    private fun setHexColor(target: Color, hex: String) {
        val start = if (hex.isNotEmpty() && hex[0] == '#') 1 else 0
        if (hex.length - start < 6) {
            target.set(GameUiPalette.TEXT_PRIMARY)
            return
        }
        val r = (hexDigit(hex[start]) shl 4) or hexDigit(hex[start + 1])
        val g = (hexDigit(hex[start + 2]) shl 4) or hexDigit(hex[start + 3])
        val b = (hexDigit(hex[start + 4]) shl 4) or hexDigit(hex[start + 5])
        target.set(r / 255f, g / 255f, b / 255f, 1f)
    }

    private fun hexDigit(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'A'..'F' -> c - 'A' + 10
        in 'a'..'f' -> c - 'a' + 10
        else -> 0
    }
}
