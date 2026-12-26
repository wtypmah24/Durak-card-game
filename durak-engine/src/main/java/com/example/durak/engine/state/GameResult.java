package com.example.durak.engine.state;

import com.example.durak.engine.model.PlayerId;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class GameResult {

    private final boolean finished;
    private final boolean draw;
    private final List<PlayerId> winnersOrder;
    private final PlayerId loserId;
    private final String summary;

    @JsonCreator
    public GameResult(
            @JsonProperty("finished") boolean finished,
            @JsonProperty("draw") boolean draw,
            @JsonProperty("winnersOrder") List<PlayerId> winnersOrder,
            @JsonProperty("loserId") PlayerId loserId,
            @JsonProperty("summary") String summary) {
        this.finished = finished;
        this.draw = draw;
        this.winnersOrder = winnersOrder != null
                ? Collections.unmodifiableList(new ArrayList<>(winnersOrder))
                : Collections.emptyList();
        this.loserId = loserId;
        this.summary = summary;
    }

    public boolean isFinished() {
        return finished;
    }

    public boolean isDraw() {
        return draw;
    }

    public List<PlayerId> getWinnersOrder() {
        return winnersOrder;
    }

    public PlayerId getLoserId() {
        return loserId;
    }

    public String getSummary() {
        return summary;
    }
}
