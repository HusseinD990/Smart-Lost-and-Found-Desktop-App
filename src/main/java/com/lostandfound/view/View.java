package com.lostandfound.view;

/**
 * Every full-window screen of the application, with the FXML file that builds it.
 * To add a new screen: create its FXML in resources/fxml and add a constant here.
 */
public enum View {
    LOGIN("login.fxml"),
    REGISTER("register.fxml"),
    MAIN("main.fxml");

    private final String fxmlFile;

    View(String fxmlFile)
    {
        this.fxmlFile = fxmlFile;
    }

    public String getFxmlPath()
    {
        return "/fxml/" + fxmlFile;
    }
}
