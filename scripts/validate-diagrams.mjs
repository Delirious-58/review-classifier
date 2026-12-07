import fs from 'node:fs/promises';
import path from 'node:path';
import { createRequire } from 'node:module';
import { pathToFileURL } from 'node:url';

const requireTools = createRequire(path.resolve('.validation-tools/package.json'));
const { JSDOM } = requireTools('jsdom');
const dom = new JSDOM('<!doctype html><html><body></body></html>');
globalThis.window = dom.window;
globalThis.document = dom.window.document;
Object.defineProperty(globalThis, 'navigator', { value: dom.window.navigator, configurable: true });
const { default: mermaid } = await import(pathToFileURL(requireTools.resolve('mermaid')).href);
mermaid.initialize({ startOnLoad: false });

const files = ['layered-architecture.md', 'c4-container.md', 'c4-component.md'];
for (const file of files) {
  const markdown = await fs.readFile(path.join('docs', file), 'utf8');
  const blocks = [...markdown.matchAll(/```mermaid\s*\n([\s\S]*?)```/g)];
  if (blocks.length !== 1) throw new Error(`${file}: expected one Mermaid diagram`);
  await mermaid.parse(blocks[0][1]);
  console.log(`Mermaid syntax valid: ${file}`);
}
dom.window.close();
