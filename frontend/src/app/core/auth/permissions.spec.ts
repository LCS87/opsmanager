import { ALL_ROLES, capabilitiesFor, INVITABLE_ROLES, ROLE_LABELS } from './permissions';

describe('permissions (RBAC de UI)', () => {
  it('ORG_ADMIN tem todas as capacidades', () => {
    const caps = capabilitiesFor('ORG_ADMIN');
    expect(Object.values(caps).every(Boolean)).toBe(true);
  });

  it('MANAGER gerencia SLA e cria departamentos, mas não gerencia organização/membros/convites/auditoria', () => {
    const caps = capabilitiesFor('MANAGER');
    expect(caps).toEqual({
      manageOrganization: false,
      manageSla: true,
      viewMembers: true,
      manageMembers: false,
      manageInvitations: false,
      createDepartment: true,
      manageDepartments: false,
      viewAudit: false,
    });
  });

  it('AUDITOR apenas visualiza membros e auditoria', () => {
    const caps = capabilitiesFor('AUDITOR');
    expect(caps).toEqual({
      manageOrganization: false,
      manageSla: false,
      viewMembers: true,
      manageMembers: false,
      manageInvitations: false,
      createDepartment: false,
      manageDepartments: false,
      viewAudit: true,
    });
  });

  it('AGENT e REQUESTER não têm capacidades administrativas', () => {
    for (const role of ['AGENT', 'REQUESTER'] as const) {
      expect(Object.values(capabilitiesFor(role)).some(Boolean)).toBe(false);
    }
  });

  it('papel ausente resulta em nenhuma capacidade', () => {
    expect(Object.values(capabilitiesFor(null)).some(Boolean)).toBe(false);
    expect(Object.values(capabilitiesFor(undefined)).some(Boolean)).toBe(false);
  });

  it('convites nunca incluem ORG_ADMIN e todos os papéis têm rótulo', () => {
    expect(INVITABLE_ROLES).not.toContain('ORG_ADMIN');
    expect(INVITABLE_ROLES).toEqual(['MANAGER', 'AGENT', 'REQUESTER', 'AUDITOR']);
    for (const role of ALL_ROLES) {
      expect(ROLE_LABELS[role]).toBeTruthy();
    }
  });
});
