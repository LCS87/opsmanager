package com.opsmanager.organizations.application.port.in;

import com.opsmanager.organizations.application.command.AcceptInvitationCommand;
import com.opsmanager.organizations.application.command.CreateInvitationCommand;
import com.opsmanager.organizations.application.query.InvitationAcceptedView;
import com.opsmanager.organizations.application.query.InvitationCreatedView;
import com.opsmanager.organizations.application.query.InvitationView;
import com.opsmanager.shared.application.security.Actor;
import java.util.List;
import java.util.UUID;

/** Casos de uso de convites (criação, listagem, revogação e aceite público). */
public interface InvitationUseCase {

    InvitationCreatedView create(Actor actor, CreateInvitationCommand command);

    List<InvitationView> list(Actor actor, String status);

    void revoke(Actor actor, UUID invitationId);

    InvitationAcceptedView accept(AcceptInvitationCommand command);
}
