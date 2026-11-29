package com.lostandfound.view;

import com.lostandfound.model.Claim;

/**
 * One line in a claims table: the claim plus the names the table shows
 * (the claim itself only stores ids).
 */
public record ClaimRow(Claim claim, String itemTitle, String claimantName) {
}
