package com.settleup.controller;

import java.time.Instant;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.settleup.dto.ApiResponse;
import com.settleup.dto.AddMemberRequest;
import com.settleup.dto.CreateGroupRequest;
import com.settleup.dto.GroupDetailsResponse;
import com.settleup.dto.GroupMemberResponse;
import com.settleup.dto.GroupResponse;
import com.settleup.service.GroupService;

@RestController
@RequestMapping("/api/groups")
public class GroupController {

    private final GroupService groupService;

    public GroupController(GroupService groupService) {
        this.groupService = groupService;
    }

    // Create group
    @PostMapping
    public ResponseEntity<ApiResponse<GroupResponse>> createGroup(
            @Valid @RequestBody CreateGroupRequest request,
            Authentication authentication) {

        GroupResponse group = groupService.createGroup(
                request, authentication.getName()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(
                new ApiResponse<>(
                        true,
                        "Group created successfully",
                        group,
                        Instant.now()
                )
        );
    }

    // Add member
    @PostMapping("/{groupId}/members")
    public ResponseEntity<ApiResponse<GroupMemberResponse>> addMember(
            @PathVariable Long groupId,
            @Valid @RequestBody AddMemberRequest request,
            Authentication authentication) {

        GroupMemberResponse member = groupService.addMember(
                groupId, request, authentication.getName()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(
                new ApiResponse<>(
                        true,
                        "Member added successfully",
                        member,
                        Instant.now()
                )
        );
    }

    // Remove member
    @DeleteMapping("/{groupId}/members/{userId}")
    public ResponseEntity<ApiResponse<Void>> removeMember(
            @PathVariable Long groupId,
            @PathVariable Long userId,
            Authentication authentication) {

        groupService.removeMember(
                groupId, userId, authentication.getName()
        );

        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Member removed successfully",
                        null,
                        Instant.now()
                )
        );
    }

    // Get all groups of logged-in user
    @GetMapping
    public ResponseEntity<ApiResponse<List<GroupResponse>>> getMyGroups(
            Authentication authentication) {

        List<GroupResponse> groups =
                groupService.getMyGroups(authentication.getName());

        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Groups fetched successfully",
                        groups,
                        Instant.now()
                )
        );
    }

    // Get group details and members
    @GetMapping("/{groupId}")
    public ResponseEntity<ApiResponse<GroupDetailsResponse>> getGroupDetails(
            @PathVariable Long groupId,
            Authentication authentication) {

        GroupDetailsResponse group = groupService.getGroupDetails(
                groupId, authentication.getName()
        );

        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Group details fetched successfully",
                        group,
                        Instant.now()
                )
        );
    }
}