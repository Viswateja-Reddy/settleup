package com.settleup.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.settleup.dto.AddMemberRequest;
import com.settleup.entity.Group;
import com.settleup.entity.GroupMember;
import com.settleup.entity.GroupRole;
import com.settleup.entity.User;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class CoreServicesUnitTest {

    @Mock private GroupRepository groupRepository;
    @Mock private GroupMemberRepository groupMemberRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks
    private GroupService groupService;

    @Test
    void addMember_nonAdminShouldThrowForbidden() {
        User nonAdmin = new User("Member", "member@test.com", "hash");
        Group group = new Group("Trip", "Desc", nonAdmin);
        GroupMember membership = new GroupMember(group, nonAdmin, GroupRole.MEMBER);

        when(groupRepository.findById(1L)).thenReturn(Optional.of(group));
        when(userRepository.findByEmail("member@test.com")).thenReturn(Optional.of(nonAdmin));
        when(groupMemberRepository.findByGroup_IdAndUser_Id(eq(1L), any())).thenReturn(Optional.of(membership));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                groupService.addMember(1L, new AddMemberRequest("other@test.com"), "member@test.com")
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }
}
