package com.lostandfound.model;

import java.time.LocalDate;

/** Reports created on one day, split by type. One point (or two) on a line chart. */
public class DailyCount {
    private final LocalDate date;
    private final int lost;
    private final int found;

    public DailyCount(LocalDate date, int lost, int found) {
        this.date = date;
        this.lost = lost;
        this.found = found;
    }

    public LocalDate getDate()
    {
        return date;
    }

    public int getLost()
    {
        return lost;
    }

    public int getFound()
    {
        return found;
    }

    public int getTotal()
    {
        return lost + found;
    }
}