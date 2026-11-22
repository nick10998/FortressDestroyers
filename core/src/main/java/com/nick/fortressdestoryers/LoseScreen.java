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

public class LoseScreen extends Table {
    private final Sound loseSound;

    public LoseScreen(Main game, int levelNumber, Sound clickSound, BitmapFont font, Texture texture){
        this.loseSound = Gdx.audio.newSound(Gdx.files.internal("lose.mp3"));
        setFillParent(true);
        setVisible(false);
        setTouchable(Touchable.enabled);
        setBackground(new TextureRegionDrawable(new TextureRegion(texture)).tint(new Color(0.9f, 0.9f, 0.9f, 0.65f)));

        BitmapFont bigFont = new BitmapFont();
        bigFont.getData().setScale(5f);
        Label.LabelStyle defeatStyle = new Label.LabelStyle(bigFont,Color.RED);
        Label titleLabel = new Label("DEFEAT", defeatStyle);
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

        Table buttonsTable = new Table();

        buttonsTable.add(returnButton).width(300f).height(75f).padRight(25f);
        buttonsTable.add(replayButton).width(300f).height(75f).padRight(25f);
        add(titleLabel).center().padBottom(100f).row();
        add(buttonsTable);
    }

    public void showDefeat() {
        loseSound.play(1f);
        setVisible(true);
    }
}
