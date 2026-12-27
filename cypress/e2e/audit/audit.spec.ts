/// <reference types="cypress" />

describe('M5 - Auditoria', () => {
  beforeEach(() => {
    // Login as auditor
    cy.visit('/login');
    cy.get('input[formControlName="email"]').type('auditor@opsmanager.test');
    cy.get('input[formControlName="password"]').type('auditor123');
    cy.get('button[type="submit"]').click();
    cy.url().should('include', '/dashboard');
  });

  it('should list audit logs', () => {
    cy.visit('/audit-logs');
    cy.url().should('include', '/audit-logs');
    cy.contains('Logs de Auditoria').should('be.visible');
  });

  it('should filter audit logs by actor', () => {
    cy.visit('/audit-logs?actorId=admin@opsmanager.test');
    cy.contains('admin@opsmanager.test').should('be.visible');
  });

  it('should filter audit logs by action', () => {
    cy.visit('/audit-logs?action=CREATE');
    cy.contains('CREATE').should('be.visible');
  });

  it('should filter audit logs by entity type', () => {
    cy.visit('/audit-logs?entityType=ServiceOrder');
    cy.contains('ServiceOrder').should('be.visible');
  });
});