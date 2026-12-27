/** Helpers de interação com o DOM para testes de componentes. */

export function byTestId<T extends Element = HTMLElement>(root: ParentNode, testId: string): T {
  const element = root.querySelector(`[data-testid="${testId}"]`) as T | null;
  if (!element) {
    throw new Error(`Elemento [data-testid="${testId}"] não encontrado.`);
  }
  return element;
}

export function queryByTestId<T extends Element = HTMLElement>(
  root: ParentNode,
  testId: string,
): T | null {
  return root.querySelector(`[data-testid="${testId}"]`) as T | null;
}

export function setInputValue(root: ParentNode, testId: string, value: string): void {
  const input = byTestId<HTMLInputElement>(root, testId);
  input.value = value;
  input.dispatchEvent(new Event('input'));
  input.dispatchEvent(new Event('blur'));
}

export function clickTestId(root: ParentNode, testId: string): void {
  byTestId(root, testId).click();
}

export function textOf(root: ParentNode, testId: string): string {
  return (byTestId(root, testId).textContent ?? '').replace(/\s+/g, ' ').trim();
}

/** Aguarda a resolução de promessas encadeadas (navegação, fechamento de diálogo etc.). */
export async function flushAsync(): Promise<void> {
  await Promise.resolve();
  await Promise.resolve();
  await new Promise((resolve) => setTimeout(resolve, 0));
}
