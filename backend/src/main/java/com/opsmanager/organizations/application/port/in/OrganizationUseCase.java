package com.opsmanager.organizations.application.port.in;

import com.opsmanager.organizations.application.command.UpdateOrganizationCommand;
import com.opsmanager.organizations.application.command.UpdateSlaPolicyCommand;
import com.opsmanager.organizations.application.query.OrganizationView;
import com.opsmanager.organizations.application.query.SlaPolicyView;
import com.opsmanager.shared.application.security.Actor;
import java.util.List;

/** Casos de uso de configurações da organização e políticas de SLA. */
public interface OrganizationUseCase {

    OrganizationView get(Actor actor);

    OrganizationView update(Actor actor, UpdateOrganizationCommand command);

    List<SlaPolicyView> listSlaPolicies(Actor actor);

    SlaPolicyView updateSlaPolicy(Actor actor, String priority, UpdateSlaPolicyCommand command);
}
