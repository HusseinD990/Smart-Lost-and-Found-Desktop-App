package com.lostandfound.service;

import com.lostandfound.model.Role;
import com.lostandfound.model.User;
import com.lostandfound.dao.UserDAO;
import org.mindrot.jbcrypt.BCrypt;

public class AuthenticationService {

    private static final int MIN_PASSWORD_LENGTH = 8;

    private final UserDAO userDAO = new UserDAO();

    /** Registers a regular user. Admins are never created through registration. */
    public User register(String username, String email, String fullName, String plainPassword)
    {
        if (plainPassword == null || plainPassword.length() < MIN_PASSWORD_LENGTH)
        {
            throw new ServiceException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }

        User user = new User(username, email, null, fullName, Role.USER);
        try
        {
            user.validate();
        }
        catch (IllegalArgumentException e)
        {
            throw new ServiceException(e.getMessage());
        }

        if (userDAO.findByUsername(user.getUsername()).isPresent())
        {
            throw new ServiceException("Username is already taken");
        }
        if (userDAO.findByEmail(user.getEmail()).isPresent())
        {
            throw new ServiceException("Email is already registered");
        }

        user.setPasswordHash(BCrypt.hashpw(plainPassword, BCrypt.gensalt()));
        userDAO.insert(user);
        return user;
    }

    /** Returns the user if the credentials are right; throws otherwise. */
    public User login(String username, String plainPassword)
    {
        // One generic message for both cases, so attackers can't tell which part was wrong
        String failure = "Invalid username or password";

        if (username == null || plainPassword == null)
        {
            throw new ServiceException(failure);
        }
        User user = userDAO.findByUsername(username.trim())
                           .orElseThrow(() -> new ServiceException(failure));

        if (!BCrypt.checkpw(plainPassword, user.getPasswordHash()))
        {
            throw new ServiceException(failure);
        }
        return user;
    }

    public void changePassword(User user, String oldPassword, String newPassword)
    {
        if (!BCrypt.checkpw(oldPassword, user.getPasswordHash()))
        {
            throw new ServiceException("Current password is incorrect");
        }
        if (newPassword == null || newPassword.length() < MIN_PASSWORD_LENGTH)
        {
            throw new ServiceException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        String hash = BCrypt.hashpw(newPassword, BCrypt.gensalt());
        userDAO.updatePasswordHash(user.getUserId(), hash);
        user.setPasswordHash(hash);
    }

    /** Only an existing admin can promote someone. */
    public void promoteToAdmin(User actor, int targetUserId)
    {
        if (actor == null || !actor.isAdmin())
        {
            throw new AuthorizationException("Only administrators can promote users");
        }
        User target = userDAO.findById(targetUserId)
                             .orElseThrow(() -> new ServiceException("User not found"));
        target.setRole(Role.ADMIN);
        userDAO.update(target);
    }
}