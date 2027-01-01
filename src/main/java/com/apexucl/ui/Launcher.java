package com.apexucl.ui;

import javafx.application.Application;

/**
 * Plain main() entry point. Running this class (instead of ApexUCLApp) lets the
 * app start from an IDE classpath without extra JavaFX module settings.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(ApexUCLApp.class, args);
    }
}
