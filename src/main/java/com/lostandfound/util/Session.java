package com.lostandfound.util;

import com.lostandfound.model.User;

/**
 * Remembers who is logged in while the app is running.
 * Controllers call Session.getCurrentUser() instead of passing the user around.
 */
public final class Session {

    private static User currentUser;

    private Session() {}

    public static void login(User user)
    {
        currentUser = user;
    }

    public static void logout()
    {
        currentUser = null;
    }

    public static User getCurrentUser()
    {
        return currentUser;
    }

    public static boolean isLoggedIn()
    {
        return currentUser != null;
    }

    public static boolean isAdmin()
    {
        return currentUser != null && currentUser.isAdmin();
    }
}
