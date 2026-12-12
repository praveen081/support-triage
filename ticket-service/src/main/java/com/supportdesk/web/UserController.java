package com.supportdesk.web;

import com.supportdesk.domain.User;
import com.supportdesk.exception.ForbiddenException;
import com.supportdesk.repository.UserRepository;
import com.supportdesk.service.TicketService;
import com.supportdesk.web.dto.UserResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserRepository users;
    private final TicketService ticketService;

    public UserController(UserRepository users, TicketService ticketService) {
        this.users = users;
        this.ticketService = ticketService;
    }

    /** Lets staff discover valid ids (e.g. for assigning tickets). */
    @GetMapping
    public List<UserResponse> list(@RequestHeader(name = "X-User-Id", required = false) Long userId) {
        User caller = ticketService.requireUser(userId);
        if (!caller.isStaff()) {
            throw new ForbiddenException("Only staff can list users");
        }
        return users.findAll().stream().map(UserResponse::from).toList();
    }
}
