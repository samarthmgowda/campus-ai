package com.campusconnect.campus_ai.controller;

import com.campusconnect.campus_ai.entity.Team;
import com.campusconnect.campus_ai.repository.TeamRepository;
import com.campusconnect.campus_ai.repository.EventRepository;
import com.campusconnect.campus_ai.repository.StudentRepository;
import com.campusconnect.campus_ai.service.AuthContext;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

@RestController
@RequestMapping("/events/{eventId}/teams")
public class TeamController {

    private final TeamRepository teamRepository;
    private final EventRepository eventRepository;
    private final StudentRepository studentRepository;

    public TeamController(TeamRepository teamRepository,
                          EventRepository eventRepository,
                          StudentRepository studentRepository) {
        this.teamRepository = teamRepository;
        this.eventRepository = eventRepository;
        this.studentRepository = studentRepository;
    }

    // GET /events/{eventId}/teams/my
    @GetMapping("/my")
    public List<Team> getMyTeams(@PathVariable Long eventId) {
        Long studentId = AuthContext.id();
        // Return teams where this student is a member
        // For now, return all teams for the event (simplified)
        return teamRepository.findByEventId(eventId);
    }

    // POST /events/{eventId}/teams
    @PostMapping
    public Team createTeam(@PathVariable Long eventId, @RequestBody Map<String, Object> body) {
        Long studentId = AuthContext.id();

        // Verify event exists
        eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Event not found: " + eventId));

        // Verify student exists
        studentRepository.findById(studentId)
                .orElseThrow(() -> new IllegalArgumentException("Student not found: " + studentId));

        String name = (String) body.get("name");
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Team name is required");
        }

        Team team = new Team();
        team.setName(name.trim());
        team.setDescription((String) body.get("description"));
        team.setMaxMembers(body.get("maxMembers") instanceof Number ? ((Number) body.get("maxMembers")).intValue() : 5);
        team.setCurrentMembers(1);
        team.setStatus("FORMING");
        team.setFormedAt(LocalDateTime.now());
        team.setEventId(eventId);
        team.setCreatedAt(LocalDateTime.now());
        team.setUpdatedAt(LocalDateTime.now());

        return teamRepository.save(team);
    }

    // POST /events/{eventId}/teams/join-by-code
    @PostMapping("/join-by-code")
    public Team joinTeamByCode(@PathVariable Long eventId, @RequestBody Map<String, Object> body) {
        Long studentId = AuthContext.id();

        String code = (String) body.get("code");
        if (code == null || code.trim().isEmpty()) {
            throw new IllegalArgumentException("Team code is required");
        }

        // Find team by code (simplified: code = team name for now)
        Team team = teamRepository.findByEventId(eventId).stream()
                .filter(t -> t.getName().equalsIgnoreCase(code.trim()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Team not found with code: " + code));

        if (team.getCurrentMembers() >= team.getMaxMembers()) {
            throw new IllegalArgumentException("Team is full");
        }

        team.setCurrentMembers(team.getCurrentMembers() + 1);
        team.setUpdatedAt(LocalDateTime.now());
        return teamRepository.save(team);
    }

    // Simple DTO for frontend compatibility
    public record TeamDto(
            Long id,
            String name,
            String code,
            Long ownerId,
            Integer members,
            Long eventId
    ) {}
}