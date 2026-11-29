package com.lostandfound.service;

import com.lostandfound.dao.UserDAO;
import com.lostandfound.model.User;

/**
 * Read-only user lookups for the UI (for example the claimant's name on the
 * admin claim-review screen).
 *
 * NOTE for Student 1: added by Student 2 because no existing service exposed user
 * names. Feel free to move this into your own service; the UI only calls getUser().
 */
public class UserService {

    private final UserDAO userDAO = new UserDAO();

    /**
     * Administrators can look up anyone; regular users only themselves.
     * The returned copy never contains the password hash.
     */
    public User getUser(User actor, int userId)
    {
        if (actor == null)
        {
            throw new AuthorizationException("You must be logged in");
        }
        if (!actor.isAdmin() && actor.getUserId() != userId)
        {
            throw new AuthorizationException("You can only view your own account");
        }
        User user = userDAO.findById(userId)
                           .orElseThrow(() -> new ServiceException("User not found"));

        User copy = new User(user.getUsername(), user.getEmail(), null, user.getFullName(), user.getRole());
        copy.setUserId(user.getUserId());
        copy.setCreatedAt(user.getCreatedAt());
        return copy;
    }
}
