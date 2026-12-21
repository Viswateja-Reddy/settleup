package com.settleup.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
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

@ExtendWith(MockitoExtension.class)
class GroupServiceTest {

    @Mock
    private GroupRepository groupRepository;
    @Mock
    private GroupMemberRepository groupMemberRepository;
    @Mock
    private UserRepository userRepository;

    private GroupService groupService;

    private User admin;
    private User member;
    private Group group;

    @BeforeEach
    void setUp() {
        groupService = new GroupService(groupRepository, groupMemberRepository, userRepository);
        admin = new User("Admin", "admin@test.com", "hash");
        admin.setId(1L);
        member = new User("Member", "member@test.com", "hash");
        member.setId(2L);
        group = new Group("Trip", "Goa trip", admin);
        ReflectionTestUtils.setField(group, "id", 10L);
    }

    @Test
    void createGroup_shouldSaveGroupAndAdminMembership() {
        when(userRepository.findByEmail("admin@test.com")).thenReturn(Optional.of(admin));
        when(groupRepository.save(any(Group.class))).thenReturn(group);

        GroupResponse res = groupService.createGroup(new CreateGroupRequest("Trip", "Goa trip"), "admin@test.com");

        assertEquals(10L, res.id());
        assertEquals("Trip", res.name());
        verify(groupMemberRepository).save(any(GroupMember.class));
    }

    @Test
    void addMember_byAdmin_shouldSucceed() {
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(userRepository.findByEmail("admin@test.com")).thenReturn(Optional.of(admin));
        when(groupMemberRepository.findByGroup_IdAndUser_Id(10L, 1L))
                .thenReturn(Optional.of(new GroupMember(group, admin, GroupRole.ADMIN)));
        when(userRepository.findByEmail("member@test.com")).thenReturn(Optional.of(member));
        when(groupMemberRepository.existsByGroup_IdAndUser_Id(10L, 2L)).thenReturn(false);
        when(groupMemberRepository.save(any(GroupMember.class)))
                .thenReturn(new GroupMember(group, member, GroupRole.MEMBER));

        GroupMemberResponse res = groupService.addMember(10L, new AddMemberRequest("member@test.com"), "admin@test.com");

        assertEquals(2L, res.userId());
        assertEquals(GroupRole.MEMBER, res.role());
    }

    @Test
    void addMember_byNonAdminMember_shouldThrowForbidden() {
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(userRepository.findByEmail("member@test.com")).thenReturn(Optional.of(member));
        when(groupMemberRepository.findByGroup_IdAndUser_Id(10L, 2L))
                .thenReturn(Optional.of(new GroupMember(group, member, GroupRole.MEMBER)));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> groupService.addMember(10L, new AddMemberRequest("other@test.com"), "member@test.com"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void addMember_duplicate_shouldThrowConflict() {
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(userRepository.findByEmail("admin@test.com")).thenReturn(Optional.of(admin));
        when(groupMemberRepository.findByGroup_IdAndUser_Id(10L, 1L))
                .thenReturn(Optional.of(new GroupMember(group, admin, GroupRole.ADMIN)));
        when(userRepository.findByEmail("member@test.com")).thenReturn(Optional.of(member));
        when(groupMemberRepository.existsByGroup_IdAndUser_Id(10L, 2L)).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> groupService.addMember(10L, new AddMemberRequest("member@test.com"), "admin@test.com"));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void removeMember_targetIsAdmin_shouldThrowConflict() {
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(userRepository.findByEmail("admin@test.com")).thenReturn(Optional.of(admin));
        when(groupMemberRepository.findByGroup_IdAndUser_Id(10L, 1L))
                .thenReturn(Optional.of(new GroupMember(group, admin, GroupRole.ADMIN)));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> groupService.removeMember(10L, 1L, "admin@test.com"));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void getGroupDetails_nonMember_shouldThrowForbidden() {
        when(userRepository.findByEmail("member@test.com")).thenReturn(Optional.of(member));
        when(groupMemberRepository.existsByGroup_IdAndUser_Id(10L, 2L)).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> groupService.getGroupDetails(10L, "member@test.com"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void getGroupDetails_member_shouldReturnMembers() {
        when(userRepository.findByEmail("admin@test.com")).thenReturn(Optional.of(admin));
        when(groupMemberRepository.existsByGroup_IdAndUser_Id(10L, 1L)).thenReturn(true);
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.findAllByGroup_Id(10L))
                .thenReturn(List.of(new GroupMember(group, admin, GroupRole.ADMIN)));

        GroupDetailsResponse details = groupService.getGroupDetails(10L, "admin@test.com");
        assertEquals(1, details.members().size());
    }
}
