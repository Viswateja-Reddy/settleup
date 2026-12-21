package com.settleup.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.settleup.dto.AddMemberRequest;
import com.settleup.dto.CreateGroupRequest;
import com.settleup.dto.GroupDetailsResponse;
import com.settleup.dto.GroupMemberResponse;
import com.settleup.dto.GroupResponse;
import com.settleup.entity.Group;
import com.settleup.entity.GroupMember;
import com.settleup.entity.GroupRole;
import com.settleup.entity.User;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.UserRepository;

@Service
public class GroupService {

    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;

    public GroupService(
            GroupRepository groupRepository,
            GroupMemberRepository groupMemberRepository,
            UserRepository userRepository) {

        this.groupRepository = groupRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.userRepository = userRepository;
    }

    // Create group and make creator ADMIN
    @Transactional
    public GroupResponse createGroup(
            CreateGroupRequest request, String email) {

        User creator = getUserByEmail(email);

        Group group = new Group(
                request.name(),
                request.description(),
                creator
        );

        Group savedGroup = groupRepository.save(group);

        GroupMember admin = new GroupMember(
                savedGroup, creator, GroupRole.ADMIN
        );

        groupMemberRepository.save(admin);

        return mapToGroupResponse(savedGroup);
    }

    // Add a member - ADMIN only
    @Transactional
    public GroupMemberResponse addMember(
            Long groupId,
            AddMemberRequest request,
            String adminEmail) {

        Group group = getGroup(groupId);
        User admin = getUserByEmail(adminEmail);

        verifyAdmin(groupId, admin.getId());

        User user = getUserByEmail(request.email());

        if (groupMemberRepository.existsByGroup_IdAndUser_Id(
                groupId, user.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "User is already a member of this group"
            );
        }

        GroupMember member = new GroupMember(
                group, user, GroupRole.MEMBER
        );

        GroupMember savedMember = groupMemberRepository.save(member);

        return mapToMemberResponse(savedMember);
    }

    // Remove a member - ADMIN only
    @Transactional
    public void removeMember(
            Long groupId, Long userId, String adminEmail) {

        getGroup(groupId);

        User admin = getUserByEmail(adminEmail);

        verifyAdmin(groupId, admin.getId());

        GroupMember member = groupMemberRepository
                .findByGroup_IdAndUser_Id(groupId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Group member not found"
                ));

        if (member.getRole() == GroupRole.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An admin cannot be removed directly"
            );
        }

        groupMemberRepository.delete(member);
    }

    // Fetch all groups belonging to logged-in user
    @Transactional(readOnly = true)
    public List<GroupResponse> getMyGroups(String email) {

        User user = getUserByEmail(email);

        return groupMemberRepository.findAllByUser_Id(user.getId())
                .stream()
                .map(member -> mapToGroupResponse(member.getGroup()))
                .toList();
    }

    // Fetch group details - members only
    @Transactional(readOnly = true)
    public GroupDetailsResponse getGroupDetails(
            Long groupId, String email) {

        User user = getUserByEmail(email);

        verifyMember(groupId, user.getId());

        Group group = getGroup(groupId);

        List<GroupMemberResponse> members =
                groupMemberRepository.findAllByGroup_Id(groupId)
                        .stream()
                        .map(this::mapToMemberResponse)
                        .toList();

        return new GroupDetailsResponse(
                group.getId(),
                group.getName(),
                group.getDescription(),
                group.getCreatedBy().getId(),
                group.getCreatedAt(),
                members
        );
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"
                ));
    }

    private Group getGroup(Long groupId) {
        return groupRepository.findById(groupId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Group not found"
                ));
    }

    private void verifyAdmin(Long groupId, Long userId) {
        GroupMember membership = groupMemberRepository
                .findByGroup_IdAndUser_Id(groupId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You are not a member of this group"
                ));

        if (membership.getRole() != GroupRole.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only group admins can perform this action"
            );
        }
    }

    private void verifyMember(Long groupId, Long userId) {
        if (!groupMemberRepository.existsByGroup_IdAndUser_Id(
                groupId, userId)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not a member of this group"
            );
        }
    }

    private GroupResponse mapToGroupResponse(Group group) {
        return new GroupResponse(
                group.getId(),
                group.getName(),
                group.getDescription(),
                group.getCreatedBy().getId(),
                group.getCreatedAt()
        );
    }

    private GroupMemberResponse mapToMemberResponse(
            GroupMember member) {

        User user = member.getUser();

        return new GroupMemberResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                member.getRole(),
                member.getJoinedAt()
        );
    }
}