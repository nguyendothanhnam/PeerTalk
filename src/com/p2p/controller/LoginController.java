package com.p2p.controller;

import com.p2p.P2PApplication;
import com.p2p.db.Database;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class LoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    // ==========================
    //        LOGIN
    // ==========================
    @FXML
    private void onLogin() {
        String user = usernameField.getText().trim();
        String pass = passwordField.getText().trim();

        if (user.isEmpty() || pass.isEmpty()) {
            errorLabel.setText("Please fill all fields!");
            return;
        }

        try (Connection conn = Database.getConnection()) {

            String sql = "SELECT * FROM users WHERE username=? AND password=?";
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setString(1, user);
            ps.setString(2, pass);

            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                P2PApplication.setUsername(user);
                P2PApplication.startMainApp();
                return;
            }

            errorLabel.setText("Wrong username or password!");

        } catch (Exception e) {
            e.printStackTrace();
            errorLabel.setText("Database error!");
        }
    }

    // ==========================
    //       REGISTER
    // ==========================
    @FXML
    private void onRegister() {

        String user = usernameField.getText().trim();
        String pass = passwordField.getText().trim();

        if (user.isEmpty() || pass.isEmpty()) {
            errorLabel.setText("Please fill all fields!");
            return;
        }

        try (Connection conn = Database.getConnection()) {

            // Check duplicate username
            String checkSql = "SELECT * FROM users WHERE username=?";
            PreparedStatement check = conn.prepareStatement(checkSql);
            check.setString(1, user);

            ResultSet rs = check.executeQuery();
            if (rs.next()) {
                errorLabel.setText("This username already exists!");
                return;
            }

            // Insert into DB
            String insertSql = "INSERT INTO users(username, password) VALUES(?, ?)";
            PreparedStatement insert = conn.prepareStatement(insertSql);

            insert.setString(1, user);
            insert.setString(2, pass); // TODO (optional): mã hóa password

            insert.executeUpdate();

            errorLabel.setText("Account created! You can log in now.");

        } catch (Exception e) {
            e.printStackTrace();
            errorLabel.setText("Database error!");
        }
    }
}
