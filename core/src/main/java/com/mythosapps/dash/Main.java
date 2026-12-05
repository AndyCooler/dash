package com.mythosapps.dash;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.TimeUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;

public class Main extends ApplicationAdapter { // <-- Ggf. an deinen Klassennamen anpassen!
    private ShapeRenderer shapeRenderer;
    private FitViewport viewport;
    private Rectangle player;
    private Array<Rectangle> enemies;
    private long lastSpawnTime;
    private Vector3 touchPos;

    // Feste virtuelle Spielwelt (skaliert automatisch auf jedes Handy & Fenster!)
    private static final float WORLD_WIDTH = 480;
    private static final float WORLD_HEIGHT = 800;

    @Override
    public void create() {
        shapeRenderer = new ShapeRenderer();
        viewport = new FitViewport(WORLD_WIDTH, WORLD_HEIGHT);
        touchPos = new Vector3();

        // Spieler-Figur (60x60 Pixel unten mittig)
        player = new Rectangle();
        player.width = 60;
        player.height = 60;
        player.x = WORLD_WIDTH / 2f - player.width / 2f;
        player.y = 40;

        enemies = new Array<>();
        spawnEnemy();
    }

    private void spawnEnemy() {
        Rectangle enemy = new Rectangle();
        enemy.width = 50;
        enemy.height = 50;
        enemy.x = MathUtils.random(0, WORLD_WIDTH - enemy.width);
        enemy.y = WORLD_HEIGHT;
        enemies.add(enemy);
        lastSpawnTime = TimeUtils.nanoTime();
    }

    @Override
    public void render() {
        float delta = Gdx.graphics.getDeltaTime();

        // 1. Steuerung (Touch / Maus zieht den Spieler horizontal)
        if (Gdx.input.isTouched()) {
            touchPos.set(Gdx.input.getX(), Gdx.input.getY(), 0);
            viewport.unproject(touchPos); // Rechnet Bildschirm-Pixel in Spielwelt-Koordinaten um
            player.x = touchPos.x - player.width / 2f;
        }

        // Zusätzliche Tastatur-Steuerung für den Desktop-Test
        if (Gdx.input.isKeyPressed(Input.Keys.LEFT)) player.x -= 400 * delta;
        if (Gdx.input.isKeyPressed(Input.Keys.RIGHT)) player.x += 400 * delta;

        // Spieler im Bildschirm halten
        player.x = MathUtils.clamp(player.x, 0, WORLD_WIDTH - player.width);

        // 2. Gegner spawnen & bewegen
        if (TimeUtils.nanoTime() - lastSpawnTime > 700_000_000L) { // Alle 0,7 Sekunden
            spawnEnemy();
        }

        for (int i = enemies.size - 1; i >= 0; i--) {
            Rectangle enemy = enemies.get(i);
            enemy.y -= 350 * delta; // Fallgeschwindigkeit

            if (enemy.y + enemy.height < 0) {
                enemies.removeIndex(i); // Unten rausgeflogen -> entfernen
            } else if (enemy.overlaps(player)) {
                // Kollision! Spiel kurz zurücksetzen
                enemies.clear();
                player.x = WORLD_WIDTH / 2f - player.width / 2f;
                break;
            }
        }

        // 3. Zeichnen
        ScreenUtils.clear(0.12f, 0.12f, 0.16f, 1); // Dunkler Hintergrund
        viewport.apply();
        shapeRenderer.setProjectionMatrix(viewport.getCamera().combined);

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(Color.CYAN);
        shapeRenderer.rect(player.x, player.y, player.width, player.height);

        shapeRenderer.setColor(Color.CORAL);
        for (Rectangle enemy : enemies) {
            shapeRenderer.rect(enemy.x, enemy.y, enemy.width, enemy.height);
        }
        shapeRenderer.end();
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void dispose() {
        shapeRenderer.dispose();
    }
}


/*

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.ScreenUtils;
*/
/** {@link com.badlogic.gdx.ApplicationListener} implementation shared by all platforms. */
/*public class Main extends ApplicationAdapter {
    private SpriteBatch batch;
    private Texture image;

    @Override
    public void create() {
        batch = new SpriteBatch();
        image = new Texture("libgdx.png");
    }

    @Override
    public void render() {
        ScreenUtils.clear(0.15f, 0.15f, 0.2f, 1f);
        batch.begin();
        batch.draw(image, 140, 210);
        batch.end();
    }

    @Override
    public void dispose() {
        batch.dispose();
        image.dispose();
    }
}
*/
