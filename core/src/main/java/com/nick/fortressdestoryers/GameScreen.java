package com.nick.fortressdestoryers;

import com.badlogic.gdx.*;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.*;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import com.badlogic.gdx.utils.viewport.FitViewport;

public class GameScreen extends ScreenAdapter {
    private final Main game;
    private final int levelNumber;
    private World world;
    private Box2DDebugRenderer debugRenderer;
    private OrthographicCamera camera;
    private ExtendViewport viewport;
    private Stage uiStage;
    private BitmapFont font;
    private Texture texture;
    private Sound clickSound;
    private Sound enemyDefeatSound;
    private Label scoreLabel;
    private int score = 0;
    private Image boulderIcon;
    private int bouldersLeft = 7;
    //for powerup button and bar
    private TextButton powerupButton;
    private Drawable lightningDrawable;
    private Drawable disabledDrawable;
    private Drawable fireDrawable;
    private Drawable jungleDrawable;
    //Libgdx physics works best when screen pixels are converted to meters
    //each meter in my game will be 32 pixels
    public static final float pixelsPerMeter = 32f;
    public static final float myWorldWidth = 1366f / pixelsPerMeter;
    public static final float myWorldHeight = 768f / pixelsPerMeter;
    //floor variables
    private Body floorBody;
    private TextureRegion floorRegion;
    private float floorHeight;
    private Texture floorTexture;
    private float currentWorldWidth;
    private Texture backgroundTexture;
    private Catapult catapult;
    ShapeRenderer shapeRenderer;
    //victory/defeat
    private boolean levelEnded = false;
    private float outOfBouldersTimer = 0f;
    private WinScreen victoryOverlay;
    private LoseScreen defeatOverlay;
    //boulder objects
    private final Array<Boulder> activeBoulders = new Array<>();
    //enemy objects
    private final Array<Enemy> activeEnemies = new Array<>();
    //structure objects
    private final Array<Structure> activeStructures = new Array<>();
    //fairy cage objects
    private final Array<FairyCage> activeFairyCages = new Array<>();
    //lightning powerup
    private final Array<LightningPowerup> activeLightning = new Array<>();
    private float pendingLightningX = -1f;


    public GameScreen(Main game, int levelNumber, Sound clickSound) {
        this.game = game;
        this.levelNumber = levelNumber;
        this.clickSound = clickSound;
    }

    public void show() {
        camera = new OrthographicCamera();
        viewport = new ExtendViewport(myWorldWidth, myWorldHeight, camera);
        //creates a world with gravity of 10 m/s
        world = new World(new Vector2(0, -10f), true);
        debugRenderer = new Box2DDebugRenderer();
        //background textures
        backgroundTexture = new Texture(Gdx.files.internal("grasslandbackground.jpg"));
        floorTexture = new Texture(Gdx.files.internal("dirtfloor.jpg"));
        floorTexture.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        floorRegion = new TextureRegion(floorTexture);
        floorHeight = 2f;
        createFloor();
        uiStage = new Stage(new FitViewport(1366, 768));

        //necessary for the catapult
        shapeRenderer = new ShapeRenderer();
        catapult = new Catapult(world, 6f, 4f);

        enemyDefeatSound = Gdx.audio.newSound(Gdx.files.internal("enemyDefeatSound(trim).mp3"));

        loadLevel(levelNumber);

        // the contact listener can detect collisions between objects
        world.setContactListener(new ContactListener() {
            //this detects collisions
            @Override
            public void beginContact(Contact contact) {
                Fixture fixtureA = contact.getFixtureA();
                Fixture fixtureB = contact.getFixtureB();
                Object dataA = fixtureA.getUserData();
                Object dataB = fixtureB.getUserData();
                float boulderMinDangerSpeed = 3.0f;
                // type 1: boulder hits enemy
                if (dataA instanceof Boulder && dataB instanceof Enemy) {
                    if (((Boulder) dataA).getBody().getLinearVelocity().len() >= boulderMinDangerSpeed) {
                        ((Enemy) dataB).markForDestruction();
                    }
                } else if (dataB instanceof Boulder && dataA instanceof Enemy) {
                    if (((Boulder) dataB).getBody().getLinearVelocity().len() >= boulderMinDangerSpeed) {
                        ((Enemy) dataA).markForDestruction();
                    }
                }
                //Checks if first contact of a lightning boulder hits anything other than the catapult
                if (dataA instanceof Boulder && !(dataB instanceof Catapult)) {
                    Boulder b = (Boulder) dataA;
                    if (b.shouldTriggerLightning()) {
                        pendingLightningX = b.getBody().getPosition().x;
                    }
                } else if (dataB instanceof Boulder && !(dataA instanceof Catapult)) {
                    Boulder b = (Boulder) dataB;
                    if (b.shouldTriggerLightning()) {
                        pendingLightningX = b.getBody().getPosition().x;
                    }
                }

                //if lightning hits things on the way down
                if (dataA instanceof LightningPowerup) {
                    handleLightningHit((LightningPowerup) dataA, fixtureB);
                } else if (dataB instanceof LightningPowerup) {
                    handleLightningHit((LightningPowerup) dataB, fixtureA);
                }
                //checks if fire boulder hits a burnable structure
                if (dataA instanceof Boulder && dataB instanceof Structure) {
                    if (((Boulder) dataA).isFire()) {
                        ((Structure) dataB).setBurning(true);
                    }
                } else if (dataB instanceof Boulder && dataA instanceof Structure) {
                    if (((Boulder) dataB).isFire()) {
                        ((Structure) dataA).setBurning(true);
                    }
                }
                //fire spreads when a burning structure touches another structure
                if (dataA instanceof Structure && dataB instanceof Structure) {
                    Structure sA = (Structure) dataA;
                    Structure sB = (Structure) dataB;
                    if (sA.isBurning() && !sB.isBurning()) {
                        sB.setBurning(true);
                    } else if (sB.isBurning() && !sA.isBurning()) {
                        sA.setBurning(true);
                    }
                }
                //if an enemy is touching a burning structure, they are defeated
                if (dataA instanceof Structure && ((Structure) dataA).isBurning() && dataB instanceof Enemy) {
                    ((Enemy) dataB).markForDestruction();
                }
                else if (dataB instanceof Structure && ((Structure) dataB).isBurning() && dataA instanceof Enemy) {
                    ((Enemy) dataA).markForDestruction();
                }
                //Jungle boulders will instantly break structures instead of damaging them
                //normal boulders will only damage structures
                if (dataA instanceof Boulder && dataB instanceof Structure) {
                    Boulder b = (Boulder) dataA;
                    if (b.isJungle()) {
                        ((Structure) dataB).markForDestruction();
                    } else if (b.getBody().getLinearVelocity().len() >= boulderMinDangerSpeed) {
                        ((Structure) dataB).takeDamage();
                    }
                } else if (dataB instanceof Boulder && dataA instanceof Structure) {
                    Boulder b = (Boulder) dataB;
                    if (b.isJungle()) {
                        ((Structure) dataA).markForDestruction();
                    } else if (b.getBody().getLinearVelocity().len() >= boulderMinDangerSpeed) {
                        ((Structure) dataA).takeDamage();
                    }
                }
                //type 3: fast moving structure hits enemy
                float dangerSpeed = 3.0f;
                if (dataA instanceof Structure && dataB instanceof Enemy) {
                    float structureSpeed = ((Structure) dataA).getBody().getLinearVelocity().len();
                    if (structureSpeed >= dangerSpeed) {
                        ((Enemy) dataB).markForDestruction();
                    }
                } else if (dataB instanceof Structure && dataA instanceof Enemy) {
                    float structureSpeed = ((Structure) dataB).getBody().getLinearVelocity().len();
                    if (structureSpeed >= dangerSpeed) {
                        ((Enemy) dataA).markForDestruction();
                    }
                }
                //type 3B: fast moving structure hits fairy cage
                if (dataA instanceof Structure && dataB instanceof FairyCage) {
                    float structureSpeed = ((Structure) dataA).getBody().getLinearVelocity().len();
                    if (structureSpeed >= dangerSpeed) {
                        ((FairyCage) dataB).breakCage();
                    }
                } else if (dataB instanceof Structure && dataA instanceof FairyCage) {
                    float structureSpeed = ((Structure) dataB).getBody().getLinearVelocity().len();
                    if (structureSpeed >= dangerSpeed) {
                        ((FairyCage) dataA).breakCage();
                    }
                }
                //type 4: boulder hits fairy cage
                if (dataA instanceof Boulder && dataB instanceof FairyCage) {
                    if (((Boulder) dataA).getBody().getLinearVelocity().len() >= boulderMinDangerSpeed) {
                        ((FairyCage) dataB).breakCage();
                    }
                } else if (dataB instanceof Boulder && dataA instanceof FairyCage) {
                    if (((Boulder) dataB).getBody().getLinearVelocity().len() >= boulderMinDangerSpeed) {
                        ((FairyCage) dataA).breakCage();
                    }
                }
            }

            @Override
            public void endContact(Contact contact) {
            }

            @Override
            public void preSolve(Contact contact, Manifold manifold) {
                Fixture fixtureA = contact.getFixtureA();
                Fixture fixtureB = contact.getFixtureB();
                Object dataA = fixtureA.getUserData();
                Object dataB = fixtureB.getUserData();

                // this makes sure jungle boulders stop for nothing
                if (dataA instanceof Boulder && ((Boulder) dataA).isJungle()) {
                    if (fixtureB.getFilterData().categoryBits != Collisions.FLOOR) {
                        contact.setEnabled(false);
                    }
                } else if (dataB instanceof Boulder && ((Boulder) dataB).isJungle()) {
                    if (fixtureA.getFilterData().categoryBits != Collisions.FLOOR) {
                        contact.setEnabled(false);
                    }
                }
            }

            @Override
            public void postSolve(Contact contact, ContactImpulse contactImpulse) {
            }
        });

        font = new BitmapFont();
        font.getData().setScale(2f);
        BitmapFont topLeftFont = new BitmapFont();
        topLeftFont.getData().setScale(3f);
        Label.LabelStyle topLeftLabelStyle = new Label.LabelStyle(topLeftFont, Color.BLACK);
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.fill();
        texture = new Texture(pixmap);
        pixmap.dispose();

        //labels and tables for UI elements
        topLeftLabelStyle.background = new TextureRegionDrawable(new TextureRegion(texture)).tint(new Color(1, 0, 1, 0.7f));
        Label levelLabel = new Label("Level " + levelNumber, topLeftLabelStyle);
        levelLabel.setAlignment(Align.center);
        scoreLabel = new Label("Score: " + score, topLeftLabelStyle);
        scoreLabel.setAlignment(Align.center);
        Texture boulderIconTexture = new Texture(Gdx.files.internal("boulder.png"));
        boulderIcon = new Image(boulderIconTexture);
        Label boulderLabel = new Label("x" + bouldersLeft, topLeftLabelStyle);
        Table boulderTable = new Table();
        boulderTable.add(boulderIcon).size(36f, 36f).padRight(5f);
        boulderTable.add(boulderLabel);

        TextButton.TextButtonStyle returnButtonStyle = new TextButton.TextButtonStyle();
        //return to level menu button
        returnButtonStyle.font = font;
        returnButtonStyle.fontColor = Color.BLACK;
        returnButtonStyle.up = new TextureRegionDrawable(new TextureRegion(texture)).tint(new Color(0.8f, 0.2f, 0.2f, 1f));
        returnButtonStyle.down = new TextureRegionDrawable(new TextureRegion(texture)).tint(new Color(0.4f, 0.1f, 0.1f, 1f));
        TextButton returnButton = new TextButton("Exit Level", returnButtonStyle);
        returnButton.addListener(new ClickListener() {
            public void clicked(InputEvent event, float x, float y) {
                clickSound.play(1f);
                game.setScreen(new LevelsMenu(game, game.batch, game.camera, clickSound));
            }
        });
        //powerup button
        disabledDrawable = new TextureRegionDrawable(new TextureRegion(texture)).tint(Color.GRAY);
        lightningDrawable = new TextureRegionDrawable(new TextureRegion(texture)).tint(new Color(0.2f,0.8f,1.0f,1f));
        fireDrawable = new TextureRegionDrawable(new TextureRegion(texture)).tint(new Color(1.0f,0.3f,0.1f,1f));
        jungleDrawable = new TextureRegionDrawable(new TextureRegion(texture)).tint(new Color(0.01f,0.5f,0.32f,1f));
        TextButton.TextButtonStyle powerupButtonStyle = new TextButton.TextButtonStyle();
        powerupButtonStyle.font = font;
        powerupButtonStyle.fontColor = Color.BLACK;
        powerupButtonStyle.disabledFontColor = Color.DARK_GRAY;
        powerupButtonStyle.up = disabledDrawable;
        powerupButtonStyle.down = new TextureRegionDrawable(new TextureRegion(texture)).tint(new Color(0.4f, 0.4f, 0.4f, 1f));
        powerupButtonStyle.disabled = disabledDrawable;

        powerupButton = new TextButton("No Powerup", powerupButtonStyle);
        powerupButton.setDisabled(true);
        powerupButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                if (powerupButton.isDisabled()) return;
                clickSound.play(1f);
                catapult.armPowerup(catapult.getStoredPowerup());
                powerupButton.setText("Enchanted!");
            }
        });
        //format for level and score boxes
        Table leftInfoTable = new Table();
        leftInfoTable.add(levelLabel).left().padRight(50f);
        leftInfoTable.add(scoreLabel).left();
        Table topTable = new Table();
        topTable.setFillParent(true);
        topTable.top();
        topTable.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.childrenOnly);
        topTable.add(leftInfoTable).left().pad(50f).expandX();
        topTable.add(returnButton).right().pad(20f).width(180f).height(45f);
        topTable.row();
        Table secondRowLeftTable = new Table();
        secondRowLeftTable.add(boulderTable).padRight(30f);
        secondRowLeftTable.add(powerupButton).width(240f).height(50f);
        topTable.add(secondRowLeftTable).left().pad(50f);

        // multiplexer allows both my back button and drag+hold controls to be processed even with uiStage
        InputMultiplexer multiplexer = new InputMultiplexer();
        multiplexer.addProcessor(uiStage);
        multiplexer.addProcessor(new InputAdapter() {
            private final Vector2 worldTouch = new Vector2();

            private void updateTouchingCoordinates(float screenX, float screenY) {
                viewport.unproject(worldTouch.set(screenX, screenY));
            }

            @Override
            public boolean touchDown(int screenX, int screenY, int pointer, int button) {
                if (levelEnded) return false;
                if (bouldersLeft <= 0) return false;
                updateTouchingCoordinates(screenX, screenY);
                catapult.onTouchPress(worldTouch);
                return true;
            }

            @Override
            public boolean touchDragged(int screenX, int screenY, int pointer) {
                if (levelEnded) return false;
                updateTouchingCoordinates(screenX, screenY);
                catapult.onTouchDragging(worldTouch);
                return true;
            }

            @Override
            public boolean touchUp(int screenX, int screenY, int pointer, int button) {
                if (bouldersLeft <= 0) return false;
                if (levelEnded) return false;
                updateTouchingCoordinates(screenX, screenY);
                Boulder newBoulder = catapult.onTouchRelease(worldTouch);
                if (newBoulder != null) {
                    activeBoulders.add(newBoulder);
                    bouldersLeft--;
                    boulderLabel.setText("x" + bouldersLeft);
                }
                return true;
            }
        });
        victoryOverlay = new WinScreen(game, levelNumber, clickSound, font, texture);
        defeatOverlay = new LoseScreen(game, levelNumber, clickSound, font, texture);

        Gdx.input.setInputProcessor(multiplexer);
        uiStage.addActor(topTable);
        uiStage.addActor(victoryOverlay);
        uiStage.addActor(defeatOverlay);
    }

    private void createFloor() {
        BodyDef bodyDef = new BodyDef();
        bodyDef.type = BodyDef.BodyType.StaticBody;

        bodyDef.position.set(myWorldWidth / 2f, 1f);
        //floor created in the world
        floorBody = world.createBody(bodyDef);
        //collision for the floor
        PolygonShape shape = new PolygonShape();
        shape.setAsBox(200f, 1f);

        FixtureDef fixtureDef = new FixtureDef();
        fixtureDef.shape = shape;
        fixtureDef.density = 0.0f;
        fixtureDef.filter.categoryBits = Collisions.FLOOR;
        fixtureDef.filter.maskBits = (short) (Collisions.CATAPULT | Collisions.BOULDER | Collisions.ENEMY | Collisions.ENVIRONMENT);
        floorBody.createFixture(fixtureDef);
        shape.dispose();
    }

    private void loadLevel(int level){
        switch(level) {
            case 1:
                activeEnemies.add(new Enemy(world,30f,3f,2f,4f));
                activeEnemies.add(new Enemy(world,31f,10f,2f,4f));
                activeStructures.add(new Structure(world,28f,11f,1f,6f));
                activeStructures.add(new Structure(world,33f,11f,1f,6f));
                activeStructures.add(new Structure(world,30f,15f,8f,1f));
                activeStructures.add(new Structure(world,20f,3f,1f,7f));
                activeStructures.add(new Structure(world,24f,10f,8f,1f));
                activeStructures.add(new Structure(world,27f,3f,1f,6f));
                activeStructures.add(new Structure(world,33f,3f,1f,6f));
                activeStructures.add(new Structure(world,30f,9f,8f,1f));
                activeFairyCages.add(new FairyCage(world,catapult, Catapult.Powerups.LIGHTNING,24f,3f,3f,3f));
                break;
            case 2:
                activeStructures.add(new Structure(world,25f,3f,1f,5f));
                activeStructures.add(new Structure(world,35f,3f,1f,5f));
                activeStructures.add(new Structure(world,30f,8f,12f,1f));
                activeStructures.add(new Structure(world,25f,9f,1f,2f));
                activeStructures.add(new Structure(world,35f,9f,1f,2f));
                activeStructures.add(new Structure(world, 30f,11f,12f,1f));
                activeStructures.add(new Structure(world,27f,12f,1f,3f));
                activeEnemies.add(new Enemy(world,27f,3f,2f,4f));
                activeEnemies.add(new Enemy(world,30f,3f,2f,4f));
                activeEnemies.add(new Enemy(world,33f,3f,2f,4f));
                activeEnemies.add(new Enemy(world,31f,12f,2f,4f));
                activeBoulders.add(new Boulder(world,30f,9f,1));
                activeBoulders.add(new Boulder(world,27f,9f,1));
                activeBoulders.add(new Boulder(world,33f,9f,1));
                break;
            case 3:
                activeStructures.add(new Structure(world,20f,3f,1f,10f));
                activeStructures.add(new Structure(world,30f,3f,1f,16f));
                activeStructures.add(new Structure(world,30f,19f,5f,1f));
                activeStructures.add(new Structure(world,20f,14f,4f,1f));
                activeStructures.add(new Structure(world,38f,3f,1f,5f));
                activeStructures.add(new Structure(world,42f,3f,1f,5f));
                activeStructures.add(new Structure(world,40f,9f,6f,1f));
                activeStructures.add(new Structure(world,38f,11f,1f,5f));
                activeStructures.add(new Structure(world,42f,11f,1f,5f));
                activeStructures.add(new Structure(world,40f,17f,6f,1f));
                activeEnemies.add(new Enemy(world,20f,15f,1.5f,3f));
                activeEnemies.add(new Enemy(world,39f,3f,2f,4f));
                activeEnemies.add(new Enemy(world,39f,10f,2f,4f));
                activeFairyCages.add(new FairyCage(world,catapult, Catapult.Powerups.LIGHTNING,30f,20f,3f,3f));
                break;
            case 4:
                activeFairyCages.add(new FairyCage(world,catapult, Catapult.Powerups.FIRE,27f,19f,2f,2f));
                activeStructures.add(new Structure(world,23f,3f,1f,6f));
                activeEnemies.add(new Enemy(world,25f,3f,2f,4f));
                activeStructures.add(new Structure(world,27f,3f,1f,6f));
                activeStructures.add(new Structure(world,30f,3f,1f,6f));
                activeStructures.add(new Structure(world,34f,3f,1f,6f));
                activeStructures.add(new Structure(world,29f,10f,12f,1f));
                activeStructures.add(new Structure(world,25f,11f,1f,6f));
                activeStructures.add(new Structure(world,29f,11f,1f,6f));
                activeEnemies.add(new Enemy(world,30.5f,11f,2f,4f));
                activeStructures.add(new Structure(world,32f,11f,1f,6f));
                activeStructures.add(new Structure(world,29f,18f,8f,1f));
                activeStructures.add(new Structure(world,29f,19f,1f,6f));
                activeEnemies.add(new Enemy(world,37f,3f,2f,4f));
                break;
            case 5:
                activeFairyCages.add(new FairyCage(world,catapult, Catapult.Powerups.JUNGLE,33f,3f,3f,3f));
                activeStructures.add(new Structure(world,25f,3f,1f,6f));
                activeStructures.add(new Structure(world,30f,3f,1f,6f));
                activeStructures.add(new Structure(world,35f,3f,1f,6f));
                activeStructures.add(new Structure(world,40f,3f,1f,6f));
                activeStructures.add(new Structure(world,27f,10f,6f,1f));
                activeStructures.add(new Structure(world,37f,10f,6f,1f));
                activeStructures.add(new Structure(world,33f,11f,20f,1f));
                activeStructures.add(new Structure(world,25f,12f,1f,6f));
                activeStructures.add(new Structure(world,30f,12f,1f,6f));
                activeStructures.add(new Structure(world,35f,12f,1f,6f));
                activeStructures.add(new Structure(world,40f,12f,1f,6f));
                activeStructures.add(new Structure(world,33f,18f,20f,1f));
                activeBoulders.add(new Boulder(world,33f,12f,1f));
                activeEnemies.add(new Enemy(world, 27f, 4f, 2f, 4f));
                activeEnemies.add(new Enemy(world, 27f, 12f, 2f, 4f));
                activeEnemies.add(new Enemy(world, 37f, 4f, 2f, 4f));
                activeEnemies.add(new Enemy(world, 37f, 12f, 2f, 4f));
                break;
            case 6:

        }
    }

    //this decides what lightning will do when it contacts different kinds of objects
    private void handleLightningHit(LightningPowerup bolt, Fixture targetFixture) {
        Object target = targetFixture.getUserData();
        if (target instanceof Enemy) {
            ((Enemy) target).markForDestruction();
        } else if (target instanceof Structure) {
            ((Structure) target).markForDestruction();
        } else if (target instanceof FairyCage) {
            ((FairyCage) target).breakCage();
        } else if (targetFixture.getFilterData().categoryBits == Collisions.FLOOR) {
            //remove the lighning bolt only when it hits the floor
            bolt.markForDestruction();
        }
    }

    public void render(float sec) {
        //completely clear screen
        Gdx.gl.glViewport(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        Gdx.gl.glClearColor(0.1f, 0.1f, 0.1f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        camera.update();
        game.batch.setProjectionMatrix(camera.combined);
        //60 world iterations per second
        world.step(1 / 60f, 6, 2);
        //spawns lightning at x value that lightning boulder hits
        if (pendingLightningX >= 0) {
            activeLightning.add(new LightningPowerup(world, pendingLightningX, myWorldHeight + 2f));
            pendingLightningX = -1f;
        }

        for (int i = activeLightning.size - 1; i >= 0; i--) {
            LightningPowerup bolt = activeLightning.get(i);
            if (bolt.isMarkedForDestruction()) {
                world.destroyBody(bolt.getBody());
                bolt.dispose();
                activeLightning.removeIndex(i);
            }
        }
        for (int i = activeEnemies.size - 1; i >= 0; i--) {
            Enemy enemy = activeEnemies.get(i);
            if (enemy.isMarkedForDestruction()) {
                world.destroyBody(enemy.getBody());
                enemy.dispose();
                activeEnemies.removeIndex(i);
                enemyDefeatSound.play(1f);
                score += 100;
                scoreLabel.setText("Score: " + score);
            }
        }
        for (int i = activeStructures.size - 1; i >= 0; i--) {
            Structure structure = activeStructures.get(i);
            structure.handleBurning(sec);
            if (structure.isBurning()){
                Vector2 posA =structure.getBody().getPosition();
                for(int j =0; j <activeStructures.size; j++){
                    Structure neighbor =activeStructures.get(j);
                    if (!neighbor.isBurning() && posA.dst(neighbor.getBody().getPosition()) <= 6.5f) {
                        neighbor.setBurning(true);
                    }
                }
            }
            if (structure.isMarkedForDestruction()) {
                world.destroyBody(structure.getBody());
                structure.dispose();
                activeStructures.removeIndex(i);
            }
        }
        for (int i = activeFairyCages.size - 1; i >= 0; i--) {
            FairyCage cage = activeFairyCages.get(i);
            if (cage.isMarkedForDestruction()) {
                world.destroyBody(cage.getBody());
                cage.dispose();
                activeFairyCages.removeIndex(i);
            }
        }
        if (!levelEnded) {
            if(activeEnemies.isEmpty() && activeFairyCages.isEmpty()){
                levelEnded = true;
                scoreLabel.setText("Score: "+(score+(bouldersLeft*500)));
                score+=bouldersLeft*500;
                int highscore = Database.saveLevelWin(levelNumber, score);
                victoryOverlay.showVictory(score,highscore);
            }
            else if(bouldersLeft<=0 && activeLightning.isEmpty()) {
                outOfBouldersTimer+=sec;
                if (outOfBouldersTimer >= 4.0f) {
                    levelEnded = true;
                    defeatOverlay.showDefeat();
                }
            }
        }

        game.batch.begin();
        //draw background
        float backgroundX = camera.position.x - (viewport.getWorldWidth() / 2f);
        float backgroundY = camera.position.y - (viewport.getWorldHeight() / 2f);
        game.batch.setColor(Color.WHITE);
        game.batch.draw(backgroundTexture, backgroundX, backgroundY, viewport.getWorldWidth(), viewport.getWorldHeight());
        //tiling for the floor
        currentWorldWidth = viewport.getWorldWidth();
        int tileCount = Math.max(1, (int) currentWorldWidth);
        floorRegion.setRegion(0, 0, floorTexture.getWidth() * tileCount, floorTexture.getHeight());
        //draw floor
        float floorX = camera.position.x - (currentWorldWidth / 2f);
        float floorY = floorBody.getPosition().y - (floorHeight / 2f);
        game.batch.draw(floorRegion, floorX, floorY, currentWorldWidth, floorHeight);
        catapult.render(game.batch);
        // render game objects
        for (Boulder boulder : activeBoulders) {
            boulder.render(game.batch);
        }
        for (Enemy enemy : activeEnemies) {
            enemy.render(game.batch);
        }
        for (Structure structure : activeStructures) {
            structure.render(game.batch);
        }
        for (FairyCage fairyCage : activeFairyCages) {
            fairyCage.render(game.batch);
        }
        for (LightningPowerup bolt : activeLightning) {
            bolt.render(game.batch);
        }
        game.batch.end();
        //shows aim line
        catapult.trajectoryLine(shapeRenderer, camera);
        if (catapult.hasPowerUp()) {
            powerupButton.setDisabled(false);
            switch (catapult.getStoredPowerup()) {
                case LIGHTNING:
                    powerupButton.getStyle().up = lightningDrawable;
                    break;
                case FIRE:
                    powerupButton.getStyle().up = fireDrawable;
                    break;
                case JUNGLE:
                    powerupButton.getStyle().up = jungleDrawable;
                    break;
            }
            if (!catapult.isPowerupArmed()) {
                powerupButton.setText("Imbue " + catapult.getStoredPowerup().name());
            }
        }
        else {
            powerupButton.setDisabled(true);
            powerupButton.setText("No Powerups");
        }
        //shows collision hitboxes
        //debugRenderer.render(world, camera.combined);
        uiStage.act(sec);
        uiStage.draw();
    }

    public void resize(int width, int height) {
        int screenW = Gdx.graphics.getWidth();
        int screenH = Gdx.graphics.getHeight();
        viewport.update(screenW, screenH, true);
        uiStage.getViewport().update(screenW, screenH, true);
    }

    public void dispose() {
        backgroundTexture.dispose();
        floorTexture.dispose();
        world.dispose();
        debugRenderer.dispose();
        uiStage.dispose();
        if (shapeRenderer != null) shapeRenderer.dispose();
        if (enemyDefeatSound != null) enemyDefeatSound.dispose();
        if (catapult != null) catapult.dispose();
        for (Boulder boulder : activeBoulders) {
            boulder.dispose();
        }
        for (Structure structure : activeStructures) {
            structure.dispose();
        }
        for (FairyCage fairyCage : activeFairyCages) {
            fairyCage.dispose();
        }
        for (LightningPowerup bolt : activeLightning) {
            bolt.dispose();
        }
    }
}
