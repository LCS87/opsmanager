/// <reference types="cypress" />

describe('M5 - Login e Autenticação', () => {
  beforeEach(() => {
    // Login before each test
    cy.visit('/login');
    cy.get('input[formControlName="email"]').type('admin@opsmanager.test');
    cy.get('input[formControlName="password"]').type('admin123');
    cy.get('button[type="submit"]').click();
    cy.url().should('include', '/dashboard');
  });

  it('should login successfully with valid credentials', () => {
    cy.contains('span', 'OpsManager').should('be.visible');
  });

  it('should redirect to login when not authenticated', () => {
    cy.visit('/');
    cy.url().should('include', '/login');
  });
});