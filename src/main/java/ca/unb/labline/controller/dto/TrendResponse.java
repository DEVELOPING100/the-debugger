package ca.unb.labline.controller.dto;

import java.util.List;

/**
 * SCRUM-16: the Topic Deficiency Trend matrix for one course code.
 * terms are the column headings, oldest first ("Fall 2024", "Winter 2025", ...);
 * each topic row has one cell per term, in the same order.
 */
public record TrendResponse(String courseCode, List<String> terms, List<TopicRow> topics) {

    /** recurring = the topic was one of the most-asked-about topics in two or more terms. */
    public record TopicRow(String topic, List<TrendCell> cells, boolean recurring) {
    }

    /** percent = this topic's share of all requests that term, rounded to a whole number. */
    public record TrendCell(long count, int percent) {
    }
}
