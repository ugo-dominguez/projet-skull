package fr.miage.skull.gameservice.service;

import java.util.UUID;

public record GameFinishedEvent(UUID gameId) {}