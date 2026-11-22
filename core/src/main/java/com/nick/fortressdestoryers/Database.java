package com.nick.fortressdestoryers;

import javax.xml.crypto.Data;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Database {
    private int levelNumber;
    private int highscore;
    private boolean levelComplete;
    private static Connection connection;

    public Database(Connection connection) {
        this.connection = connection;
    }

    public static List<String[]> getData(){
        List<String[]> scoreRow = new ArrayList<>();
        String query = "SELECT levelID, highscore, levelCompleted FROM playerStats ORDER BY levelID ASC";
        try (PreparedStatement statement = connection.prepareStatement(query);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                int levelNumber = resultSet.getInt("levelID");
                int highscore = resultSet.getInt("highscore");
                boolean levelComplete = resultSet.getBoolean("levelCompleted");

                String levelString = "Level " + levelNumber;
                String scoreString = "High-score: " + highscore;
                String completeString = levelComplete ? "Completed" : "Incomplete";

                scoreRow.add(new String[]{levelString, scoreString, completeString});
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return scoreRow;
    }

    public static int getHighScore(int levelID) {
        if (connection == null) return 0;
        String query = "SELECT highscore FROM playerStats WHERE levelID = ?";
        try (PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setInt(1, levelID);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("highscore");
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    public static int saveLevelWin(int levelID, int newScore) {
        int currentHigh = getHighScore(levelID);
        int bestScore = Math.max(currentHigh, newScore);

        if (connection == null) return bestScore;

        // Updates existing row for this levelID
        String updateQuery = "UPDATE playerStats SET highscore = ?, levelCompleted = ? WHERE levelID = ?";
        try (PreparedStatement statement = connection.prepareStatement(updateQuery)) {
            statement.setInt(1, bestScore);
            statement.setBoolean(2, true);
            statement.setInt(3, levelID);
            int rowsUpdated = statement.executeUpdate();

            // If that levelID row doesn't exist in playerStats yet, insert it
            if (rowsUpdated == 0) {
                String insertQuery = "INSERT INTO playerStats (levelID, highscore, levelCompleted) VALUES (?, ?, ?)";
                try (PreparedStatement insertStmt = connection.prepareStatement(insertQuery)) {
                    insertStmt.setInt(1, levelID);
                    insertStmt.setInt(2, bestScore);
                    insertStmt.setBoolean(3, true);
                    insertStmt.executeUpdate();
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return bestScore;
    }
    public static Set<Integer> getCompletedLevels() {
        Set<Integer> completedLevels = new HashSet<>();
        if (connection == null) return completedLevels;

        String query = "SELECT levelID FROM playerStats WHERE levelCompleted = true";
        try (PreparedStatement statement = connection.prepareStatement(query);
             ResultSet rs = statement.executeQuery()) {

            while (rs.next()) {
                completedLevels.add(rs.getInt("levelID"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return completedLevels;
    }
}

