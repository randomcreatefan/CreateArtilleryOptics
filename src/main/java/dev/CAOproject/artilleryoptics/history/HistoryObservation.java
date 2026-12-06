package dev.CAOproject.artilleryoptics.history;

import dev.CAOproject.artilleryoptics.recon.ColumnGrid;

/** One observation offered to the history: a column grid taken at a world tick, with its provenance and a source label for display. */
public record HistoryObservation(ColumnGrid grid, long tick, Provenance provenance, String source) {}
