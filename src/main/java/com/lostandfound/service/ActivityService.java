package com.lostandfound.service;

import com.lostandfound.dao.ActivityDAO;
import com.lostandfound.model.Activity;
import com.lostandfound.model.User;

import java.util.List;

public class ActivityService {

    private final ActivityDAO activityDAO = new ActivityDAO();

    /** Feeds the recent-activity timeline. Most recent first. */
    public List<Activity> getRecentActivity(User actor, int limit)
    {
        if (actor == null)
        {
            throw new AuthorizationException("You must be logged in");
        }
        if (limit <= 0 || limit > 200)
        {
            throw new ServiceException("Limit must be between 1 and 200");
        }
        return activityDAO.findRecentByUser(actor.getUserId(), limit);
    }
}