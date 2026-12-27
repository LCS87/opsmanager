/// <reference types="cypress" />

describe('M5 - Service Orders (CRUD)', () => {
  const baseUrl = Cypress.env('baseUrl') || 'http://localhost:8080';
  let correlationId = '';

  beforeEach(() => {
    // Login
    cy.visit('/login');
    cy.get('input[formControlName="email"]').type('manager@opsmanager.test');
    cy.get('input[formControlName="password"]').type('manager123');
    cy.get('button[type="submit"]').click();
    cy.url().should('include', '/dashboard');
    // Generate correlation ID
    cy.visit('/');
    cy.window().then((win) => {
      // We'll use the API to create orders, so just ensure we're logged in
    });
  });

  it('should navigate to service orders page', () => {
    // Navigate to service orders
    cy.visit('/service-orders');
    cy.url().should('include', '/service-orders');
  });

  it('should list service orders with filters', () => {
    cy.visit('/service-orders?status=OPEN');
    cy.contains('OPEN').should('be.visible');
  });

  it('should create a new service order', () => {
    cy.visit('/service-orders/new');
    cy.get('input[formControlName="title"]').type('Teste OS M5 - Cypress');
    cy.get('select[formControlName="origin"]').select('REQUEST');
    cy.get('select[formControlName="priority"]').select('HIGH');
    cy.get('button[type="submit"]').click();
    cy.url().should('not include', '/new');
    cy.contains('OS número').should('be.visible');
  });

  it('should transition service order status', () => {
    // First create an order
    cy.visit('/service-orders/new');
    cy.get('input[formControlName="title"]').type('OS para transicao M5');
    cy.get('select[formControlName="origin"]').select('REQUEST');
    cy.get('select[formControlName="priority"]').select('MEDIUM');
    cy.get('button[type="submit"]').click();
    cy.url().should('not include', '/new');

    // Get the OS number and transition
    cy.contains('PATCH /status').click({ waitForAnimations: true });
    cy.contains('IN_PROGRESS').click();
    cy.contains('Status atualizado com sucesso').should('be.visible');
  });

  it('should add comment to service order', () => {
    cy.visit('/service-orders/new');
    cy.get('input[formControlName="title"]').type('OS para comentario M5');
    cy.get('select[formControlName="origin"]').select('REQUEST');
    cy.get('select[formControlName="priority"]').select('LOW');
    cy.get('button[type="submit"]').click();
    cy.url().should('not include', '/new');

    // Add comment
    cy.contains('POST /comments').click({ waitForAnimations: true });
    cy.get('textarea').type('Este é um comentário de teste M5');
    cy.get('button[type="submit"]').click();
    cy.contains('Comentário adicionado').should('be.visible');
  });
});