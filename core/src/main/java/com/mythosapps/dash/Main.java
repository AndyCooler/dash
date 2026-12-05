package com.mythosapps.dash;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Circle;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;

public class Main extends ApplicationAdapter { // <-- Ggf. an deinen Klassennamen anpassen!

    private static final int MAX_JUMPS = 4;
    private ShapeRenderer shapeRenderer;
    private SpriteBatch batch;
    private BitmapFont font;
    private final Color scoreColor = Color.valueOf("6464FF");
    private FitViewport viewport;
    private Vector3 touchPos;

    // Querformat-Spielwelt
    private static final float WORLD_WIDTH = 800;
    private static final float WORLD_HEIGHT = 480;
    private static final float BLOCK_SIZE = 40;
    private static final float SCROLL_SPEED = 260f;

    // Raumschiff & Physik
    private Rectangle ship;
    private float shipVelY = 0f;
    private boolean isGrounded = false;
    private int jumpsRemaining = MAX_JUMPS;
    private boolean isGameOver = false;

    private int score = 0;

    // NEU: Dash-Orb Zustand
    private boolean isDashing = false;
    private float dashTargetX = 0f; // X-Position des nächsten Tors, an dem der Dash endet

    private static final float FLY_SPEED = 280f;
    private static final float GRAVITY = -950f;
    private static final float JUMP_FORCE = 460f;

    // Level-Elemente (Boden, Decke, Tore, Dash Orbs)
    private Array<Rectangle> groundBlocks;
    private Array<Rectangle> ceilingBlocks;
    private Array<Rectangle> gateBlocks;
    private Array<DashOrb> dashOrbs; // NEU
    private float nextGateTimer = 1.5f;

    // NEU: Hilfsklasse für einen Dash Orb
    private static class DashOrb {
        Circle bounds;
        float gateX; // Merkt sich, wo das zugehörige Tor ist
        boolean used;

        DashOrb(float x, float y, float radius, float gateX) {
            this.bounds = new Circle(x, y, radius);
            this.gateX = gateX;
            this.used = false;
        }
    }

    @Override
    public void create() {
        shapeRenderer = new ShapeRenderer();
        batch = new SpriteBatch();
        font = new BitmapFont();
        font.getData().setScale(1.5f);
        viewport = new FitViewport(WORLD_WIDTH, WORLD_HEIGHT);
        touchPos = new Vector3();

        groundBlocks = new Array<>();
        ceilingBlocks = new Array<>();
        gateBlocks = new Array<>();
        dashOrbs = new Array<>();

        resetGame();
    }

    private void resetGame() {
        isGameOver = false;
        isDashing = false;
        shipVelY = 0f;
        isGrounded = false;
        jumpsRemaining = MAX_JUMPS;
        score = 0;

        ship = new Rectangle(110, WORLD_HEIGHT / 2f - 18, 44, 32);

        groundBlocks.clear();
        ceilingBlocks.clear();
        gateBlocks.clear();
        dashOrbs.clear();

        int blockCount = (int) (WORLD_WIDTH / BLOCK_SIZE) + 3;
        for (int i = 0; i < blockCount; i++) {
            groundBlocks.add(new Rectangle(i * BLOCK_SIZE, 0, BLOCK_SIZE, BLOCK_SIZE));
            ceilingBlocks.add(new Rectangle(i * BLOCK_SIZE, WORLD_HEIGHT - BLOCK_SIZE, BLOCK_SIZE, BLOCK_SIZE));
        }

        nextGateTimer = 1.2f;
    }

    private void spawnGate() {
        int totalPlayableRows = (int) ((WORLD_HEIGHT - 2 * BLOCK_SIZE) / BLOCK_SIZE); // 10 Reihen
        int gapSizeInBlocks = 3;
        int gapStartRow = MathUtils.random(1, totalPlayableRows - gapSizeInBlocks);

        float spawnX = WORLD_WIDTH + 220f; // Etwas weiter rechts spawnen, damit Platz für den Orb davor ist

        for (int row = 1; row <= totalPlayableRows; row++) {
            if (row < gapStartRow || row >= gapStartRow + gapSizeInBlocks) {
                gateBlocks.add(new Rectangle(spawnX, row * BLOCK_SIZE, BLOCK_SIZE, BLOCK_SIZE));
            }
        }

        // NEU: Mit 70 % Wahrscheinlichkeit einen Dash Orb vor dem Tor platzieren
        if (MathUtils.randomBoolean(0.7f)) {
            float orbX = spawnX - 160f;
            // Orb liegt auf Höhe der Tor-Mitte (oder leicht versetzt, aber sicher durchfliegbar)
            float gapCenterY = (gapStartRow + gapSizeInBlocks / 2f) * BLOCK_SIZE;
            dashOrbs.add(new DashOrb(orbX, gapCenterY, 22f, spawnX));
        }

        nextGateTimer = MathUtils.random(1.8f, 3.0f);
    }

    @Override
    public void render() {
        float delta = Math.min(Gdx.graphics.getDeltaTime(), 0.05f);

        if (isGameOver) {
            if (Gdx.input.justTouched() || Gdx.input.isKeyJustPressed(Input.Keys.SPACE) || Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
                resetGame();
            }
        } else {
            updateGame(delta);
        }

        drawGame();
    }

    private void updateGame(float delta) {
        // --- 1. Eingaben auslesen ---
        boolean flyUp = Gdx.input.isKeyPressed(Input.Keys.UP) || Gdx.input.isKeyPressed(Input.Keys.W);
        boolean flyDown = Gdx.input.isKeyPressed(Input.Keys.DOWN) || Gdx.input.isKeyPressed(Input.Keys.S);
        boolean jumpPressed = Gdx.input.isKeyJustPressed(Input.Keys.SPACE);
        boolean isHoldingInput = Gdx.input.isTouched()
            || Gdx.input.isKeyPressed(Input.Keys.SPACE)
            || Gdx.input.isKeyPressed(Input.Keys.D)
            || flyUp || flyDown;

        // Touch-Steuerung
        for (int i = 0; i < 2; i++) {
            if (Gdx.input.isTouched(i)) {
                touchPos.set(Gdx.input.getX(i), Gdx.input.getY(i), 0);
                viewport.unproject(touchPos);

                if (touchPos.x < WORLD_WIDTH / 2f) {
                    if (touchPos.y > WORLD_HEIGHT / 2f) flyUp = true;
                    else flyDown = true;
                } else if (Gdx.input.justTouched()) {
                    jumpPressed = true;
                }
            }
        }

        // --- 2. NEU: Dash-Orbs bewegen & prüfen ---
        for (int i = dashOrbs.size - 1; i >= 0; i--) {
            DashOrb orb = dashOrbs.get(i);
            orb.bounds.x -= SCROLL_SPEED * delta;
            orb.gateX -= SCROLL_SPEED * delta;

            // Aktivieren, wenn Schiff den Orb berührt UND der Spieler gedrückt hält
            if (!orb.used && isHoldingInput && Intersector.overlaps(orb.bounds, ship)) {
                isDashing = true;
                orb.used = true;
                shipVelY = 0f;
                isGrounded = false;
                // Schiff sauber auf die Y-Mitte des Orbs einrasten
                ship.y = orb.bounds.y - ship.height / 2f;
                dashTargetX = orb.gateX;
            }

            if (orb.bounds.x + orb.bounds.radius < 0) {
                dashOrbs.removeIndex(i);
            }
        }

        // --- 3. Bewegung (Dash vs. Normales Fliegen/Springen) ---
        if (isDashing) {
            dashTargetX -= SCROLL_SPEED * delta;
            shipVelY = 0f; // Waagerecht bleiben!

            // Dash endet, wenn losgelassen wird ODER das nächste Tor erreicht wurde
            if (!isHoldingInput || ship.x >= dashTargetX) {
                isDashing = false;
            }
        } else {
            if (jumpPressed && jumpsRemaining > 0) {
                shipVelY = JUMP_FORCE;
                isGrounded = false;
                jumpsRemaining--;
            } else if (flyUp) {
                shipVelY = FLY_SPEED;
                isGrounded = false;
            } else if (flyDown) {
                shipVelY = -FLY_SPEED;
            } else if (!isGrounded) {
                shipVelY += GRAVITY * delta;
            }

            ship.y += shipVelY * delta;
        }

        // --- 4. Boden-Check ---
        if (ship.y <= BLOCK_SIZE) {
            ship.y = BLOCK_SIZE;
            shipVelY = 0f;
            isGrounded = true;
            jumpsRemaining = MAX_JUMPS; // Zurücksetzen bei Bodenkontakt
        } else {
            isGrounded = false;
        }

        // --- 5. Decken-Check ---
        if (ship.y + ship.height >= WORLD_HEIGHT - BLOCK_SIZE) {
            isGameOver = true;
            return;
        }

        // --- 6. Landschaft scrollen ---
        scrollLoopBlocks(groundBlocks, delta);
        scrollLoopBlocks(ceilingBlocks, delta);

        // --- 7. Tore spawnen, bewegen & Kollision prüfen ---
        nextGateTimer -= delta;
        if (nextGateTimer <= 0) {
            spawnGate();
        }

        for (int i = gateBlocks.size - 1; i >= 0; i--) {
            Rectangle block = gateBlocks.get(i);
            block.x -= SCROLL_SPEED * delta;

            if (block.overlaps(ship)) {
                isGameOver = true;
                return;
            }
            if (block.x + block.width < 0) {
                gateBlocks.removeIndex(i);
            }
        }

        if (ship.x >= dashTargetX) {
            score = score + 1;
        }
    }

    private void scrollLoopBlocks(Array<Rectangle> blocks, float delta) {
        float maxRight = 0;
        for (Rectangle b : blocks) {
            b.x -= SCROLL_SPEED * delta;
            if (b.x > maxRight) maxRight = b.x;
        }
        for (Rectangle b : blocks) {
            if (b.x + b.width < 0) {
                b.x = maxRight + BLOCK_SIZE;
                maxRight = b.x;
            }
        }
    }

    private void drawGame() {
        ScreenUtils.clear(0.08f, 0.09f, 0.14f, 1);
        viewport.apply();
        shapeRenderer.setProjectionMatrix(viewport.getCamera().combined);

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);

        // Boden- & Deckenblöcke
        shapeRenderer.setColor(0.25f, 0.32f, 0.45f, 1);
        for (Rectangle b : groundBlocks) shapeRenderer.rect(b.x, b.y, b.width, b.height);
        for (Rectangle b : ceilingBlocks) shapeRenderer.rect(b.x, b.y, b.width, b.height);

        // Tor-Blöcke
        shapeRenderer.setColor(0.85f, 0.28f, 0.35f, 1);
        for (Rectangle b : gateBlocks) shapeRenderer.rect(b.x, b.y, b.width, b.height);

        // Dash Orbs zeichnen
        for (DashOrb orb : dashOrbs) {
            shapeRenderer.setColor(orb.used ? Color.GRAY : Color.GOLD);
            shapeRenderer.circle(orb.bounds.x, orb.bounds.y, orb.bounds.radius * 0.72f);
        }

        // Schiff zeichnen
        shapeRenderer.setColor(isDashing ? Color.CYAN : Color.GREEN);
        shapeRenderer.rect(ship.x, ship.y, ship.width, ship.height);

        shapeRenderer.end();

        // Score zeichnen (oben links)
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        font.setColor(scoreColor);
        font.draw(batch, "Score: " + score, 20, WORLD_HEIGHT - 15);
        batch.end();
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void dispose() {
        shapeRenderer.dispose();
        batch.dispose();
        font.dispose();
    }
}
