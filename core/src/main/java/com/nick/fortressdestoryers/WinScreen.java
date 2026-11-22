package com.nick.fortressdestoryers;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;

public class WinScreen extends Table {
    private final Label scoreLabel;
    private final Label highScoreLabel;
    private final Sound winTrumpets;

    public WinScreen(Main game, int levelNumber, Sound clickSound, BitmapFont font, Texture texture){
        this.winTrumpets = Gdx.audio.newSound(Gdx.files.internal("victory.mp3"));
        setFillParent(true);
        setVisible(false);
        setTouchable(Touchable.enabled);
        setBackground(new TextureRegionDrawable(new TextureRegion(texture)).tint(new Color(0.9f, 0.9f, 0.9f, 0.65f)));


        BitmapFont bigFont = new BitmapFont();
        bigFont.getData().setScale(5f);
        Label.LabelStyle labelStyle = new Label.LabelStyle(font,Color.BLACK);
        Label.LabelStyle victoryStyle = new Label.LabelStyle(bigFont,Color.YELLOW);
        Label titleLabel = new Label("VICTORY", victoryStyle);
        scoreLabel = new Label("Score: 0", labelStyle);
        highScoreLabel = new Label("High-score: 0", labelStyle);
        TextButton.TextButtonStyle buttonStyle = new TextButton.TextButtonStyle();
        buttonStyle.font = font;
        buttonStyle.fontColor = Color.BLACK;
        buttonStyle.up = new TextureRegionDrawable(new TextureRegion(texture)).tint(new Color(0.2f, 0.8f, 0.2f, 1f));
        buttonStyle.down = new TextureRegionDrawable(new TextureRegion(texture)).tint(new Color(0.1f, 0.5f, 0.1f, 1f));

        TextButton returnButton = new TextButton("Return to Levels Menu", buttonStyle);
        returnButton.addListener(new ClickListener(){
            @Override
            public void clicked(InputEvent event, float x, float y){
                clickSound.play(1f);
                game.setScreen(new LevelsMenu(game,game.batch,game.camera,clickSound));
            }
        });
        TextButton replayButton = new TextButton("Replay Level",buttonStyle);
        replayButton.addListener(new ClickListener(){
            @Override
            public void clicked(InputEvent event, float x, float y){
                clickSound.play(1f);
                game.setScreen(new GameScreen(game,levelNumber,clickSound));
            }
        });
        TextButton nextButton = new TextButton("Continue to next level", buttonStyle);
        nextButton.addListener(new ClickListener(){
            @Override
            public void clicked(InputEvent event,float x, float y){
                clickSound.play(1f);
                game.setScreen(new GameScreen(game, levelNumber+1,clickSound));
            }
        });

        Table scoresTable = new Table();
        Table buttonsTable = new Table();

        scoresTable.add(scoreLabel).padRight(40f);
        scoresTable.add(highScoreLabel);

        buttonsTable.add(returnButton).width(300f).height(75f).padRight(25f);
        buttonsTable.add(replayButton).width(300f).height(75f).padRight(25f);
        buttonsTable.add(nextButton).width(300f).height(75f);

        add(titleLabel).center().padBottom(30f).row();
        add(scoresTable).padBottom(20f).row();
        add(buttonsTable);

    }

    public void showVictory(int score, int highScore) {
        scoreLabel.setText("Score: " + score);
        highScoreLabel.setText("High-score: " + highScore);
        winTrumpets.play(1f);
        setVisible(true);
    }
}
