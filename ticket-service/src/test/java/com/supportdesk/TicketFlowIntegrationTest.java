package com.supportdesk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.supportdesk.domain.Role;
import com.supportdesk.domain.User;
import com.supportdesk.repository.CommentRepository;
import com.supportdesk.repository.TicketRepository;
import com.supportdesk.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** End-to-end API tests against an in-memory H2 database (ML triage disabled, rules are used). */
@SpringBootTest(properties = {"triage.service.enabled=false", "app.seed-demo-data=false"})
@AutoConfigureMockMvc
class TicketFlowIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private UserRepository users;
    @Autowired private TicketRepository tickets;
    @Autowired private CommentRepository comments;

    private User admin;
    private User agentA;
    private User agentB;
    private User customer;
    private User otherCustomer;

    @BeforeEach
    void setUp() {
        comments.deleteAll();
        tickets.deleteAll();
        users.deleteAll();
        admin = users.save(new User("Admin", "admin@test.io", Role.ADMIN));
        agentA = users.save(new User("Agent A", "a@test.io", Role.AGENT));
        agentB = users.save(new User("Agent B", "b@test.io", Role.AGENT));
        customer = users.save(new User("Customer", "c@test.io", Role.CUSTOMER));
        otherCustomer = users.save(new User("Other", "o@test.io", Role.CUSTOMER));
    }

    @Test
    void creatingATicketTriagesAndAssignsIt() throws Exception {
        mvc.perform(createTicket(customer, "Charged twice", "I was charged twice on my invoice, please refund"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("BILLING"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.triageSource").value("RULES"))
                .andExpect(jsonPath("$.assigneeId").value(agentA.getId()));
    }

    @Test
    void ticketsAreSpreadEvenlyAcrossAgents() throws Exception {
        for (int i = 0; i < 4; i++) {
            mvc.perform(createTicket(customer, "Question " + i, "How do I change my settings?"))
                    .andExpect(status().isCreated());
        }
        assertThat(tickets.countByAssigneeId(agentA.getId())).isEqualTo(2);
        assertThat(tickets.countByAssigneeId(agentB.getId())).isEqualTo(2);
    }

    @Test
    void requestWithoutUserHeaderIsUnauthorized() throws Exception {
        mvc.perform(post("/api/tickets").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"t\",\"description\":\"d\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void blankTitleIsRejected() throws Exception {
        mvc.perform(createTicket(customer, " ", "some description"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists());
    }

    @Test
    void customerCannotReadSomeoneElsesTicket() throws Exception {
        long id = createAndGetId(customer, "My ticket", "Something is broken");

        mvc.perform(get("/api/tickets/" + id).header("X-User-Id", otherCustomer.getId()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/tickets/" + id).header("X-User-Id", customer.getId()))
                .andExpect(status().isOk());
    }

    @Test
    void customersOnlySeeTheirOwnTicketsInTheList() throws Exception {
        createAndGetId(customer, "Mine", "How do I do this?");
        createAndGetId(otherCustomer, "Theirs", "How do I do that?");

        mvc.perform(get("/api/tickets").header("X-User-Id", customer.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].title").value("Mine"));
    }

    @Test
    void paginationAndFiltersWork() throws Exception {
        for (int i = 0; i < 3; i++) {
            createAndGetId(customer, "Ticket " + i, "How do I do this?");
        }

        mvc.perform(get("/api/tickets?size=2").header("X-User-Id", admin.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        mvc.perform(get("/api/tickets?status=CLOSED").header("X-User-Id", admin.getId()))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void fullLifecycleFollowsTheStateMachine() throws Exception {
        long id = createAndGetId(customer, "Cannot login", "I cannot login to my account");

        // Skipping a step is a conflict.
        mvc.perform(statusUpdate(agentA, id, "RESOLVED")).andExpect(status().isConflict());

        mvc.perform(statusUpdate(agentA, id, "IN_PROGRESS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        mvc.perform(statusUpdate(agentA, id, "RESOLVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolvedAt").exists());
        mvc.perform(statusUpdate(customer, id, "CLOSED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        // CLOSED is terminal.
        mvc.perform(statusUpdate(admin, id, "IN_PROGRESS")).andExpect(status().isConflict());
    }

    @Test
    void agentCannotTouchTicketsAssignedToSomeoneElse() throws Exception {
        long id = createAndGetId(customer, "Help", "How do I reset this?"); // goes to agent A

        mvc.perform(statusUpdate(agentB, id, "IN_PROGRESS")).andExpect(status().isForbidden());
    }

    @Test
    void onlyAdminsCanReassign() throws Exception {
        long id = createAndGetId(customer, "Help", "How do I reset this?");

        mvc.perform(patch("/api/tickets/" + id + "/assignee").header("X-User-Id", agentA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":" + agentB.getId() + "}"))
                .andExpect(status().isForbidden());

        mvc.perform(patch("/api/tickets/" + id + "/assignee").header("X-User-Id", admin.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":" + agentB.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(agentB.getId()));

        // A customer is not a valid assignee.
        mvc.perform(patch("/api/tickets/" + id + "/assignee").header("X-User-Id", admin.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":" + customer.getId() + "}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void commentsCanBeAddedAndReadByParticipants() throws Exception {
        long id = createAndGetId(customer, "Help", "How do I reset this?");

        mvc.perform(post("/api/tickets/" + id + "/comments").header("X-User-Id", agentA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"Looking into it\"}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/tickets/" + id + "/comments").header("X-User-Id", customer.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].body").value("Looking into it"));

        mvc.perform(get("/api/tickets/" + id + "/comments").header("X-User-Id", otherCustomer.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    void statsAreVisibleToStaffOnly() throws Exception {
        createAndGetId(customer, "Down", "Production is down, all users affected");

        mvc.perform(get("/api/stats/summary").header("X-User-Id", admin.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byStatus.OPEN").value(1))
                .andExpect(jsonPath("$.byPriority.URGENT").value(1))
                .andExpect(jsonPath("$.agentWorkload.length()").value(2));

        mvc.perform(get("/api/stats/summary").header("X-User-Id", customer.getId()))
                .andExpect(status().isForbidden());
    }

    // ---------- helpers ----------

    private org.springframework.test.web.servlet.RequestBuilder createTicket(User user, String title, String description)
            throws Exception {
        String body = mapper.writeValueAsString(java.util.Map.of("title", title, "description", description));
        return post("/api/tickets").header("X-User-Id", user.getId())
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private long createAndGetId(User user, String title, String description) throws Exception {
        MvcResult result = mvc.perform(createTicket(user, title, description))
                .andExpect(status().isCreated()).andReturn();
        JsonNode json = mapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }

    private org.springframework.test.web.servlet.RequestBuilder statusUpdate(User user, long ticketId, String status)
            throws Exception {
        return patch("/api/tickets/" + ticketId + "/status").header("X-User-Id", user.getId())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + status + "\"}");
    }
}
