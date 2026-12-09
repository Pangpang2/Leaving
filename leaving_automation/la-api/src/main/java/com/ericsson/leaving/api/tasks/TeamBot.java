package com.ericsson.leaving.api.tasks;

import com.ericsson.leaving.api.models.jpa.TeamInfo;
import com.ericsson.leaving.api.models.jpa.retirement.RetireTeam;
import com.ericsson.leaving.api.services.ContactService;
import com.ericsson.leaving.api.services.MemberService;
import com.ericsson.leaving.api.services.RetireContactService;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TeamBot {
    private final Logger logger = LoggerFactory.getLogger(TeamBot.class);

    private final ContactService contactService;
    private final RetireContactService retireContactService;
    private final MemberService memberService;

    public TeamBot(ContactService contactService, RetireContactService retireContactService,
                   MemberService memberService) {
        this.contactService = contactService;
        this.retireContactService = retireContactService;
        this.memberService = memberService;
    }

    @Scheduled(fixedRate = 24 * 60 * 60 * 1000)
    public void syncTeam() {
        // sync leaving teams
        for (TeamInfo team : contactService.getAllTeams()) {
            if (StringUtils.isEmpty(team.getRoleId())) {
                continue;
            }
            memberService.fetchEmployeesByRole(team);
        }
        // sync retirement teams
        for (RetireTeam team : retireContactService.getAllTeams()) {
            if (StringUtils.isEmpty(team.getRoleId())) {
                continue;
            }
            memberService.fetchEmployeesForRetirement(team);
        }
        memberService.encryptPersonalInfo();
    }
}
