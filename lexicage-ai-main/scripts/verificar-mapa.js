#!/usr/bin/env node
'use strict';

const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..');
const mapaJsonPath = path.join(root, 'docs', 'mapa.json');
const mapaMdPath = path.join(root, 'docs', 'MAPA.md');

function fail(msg) {
  console.error(`ERRO [verificar-mapa]: ${msg}`);
  process.exit(1);
}

if (!fs.existsSync(mapaJsonPath)) fail('docs/mapa.json não encontrado.');
if (!fs.existsSync(mapaMdPath)) fail('docs/MAPA.md não encontrado.');

let mapa;
try {
  mapa = JSON.parse(fs.readFileSync(mapaJsonPath, 'utf8'));
} catch (err) {
  fail(`docs/mapa.json inválido: ${err.message}`);
}

if (!Array.isArray(mapa.nodes) || mapa.nodes.length === 0) {
  fail('docs/mapa.json deve conter array não-vazio `nodes`.');
}
if (!Array.isArray(mapa.edges) || mapa.edges.length === 0) {
  fail('docs/mapa.json deve conter array não-vazio `edges`.');
}

const mapaMd = fs.readFileSync(mapaMdPath, 'utf8');
const nodeIds = new Set();

for (const node of mapa.nodes) {
  if (!node.id || !node.file) {
    fail(`Nó malformado em docs/mapa.json: ${JSON.stringify(node)}`);
  }
  if (nodeIds.has(node.id)) {
    fail(`ID de nó duplicado em docs/mapa.json: ${node.id}`);
  }
  nodeIds.add(node.id);

  const absFile = path.join(root, node.file);
  if (!fs.existsSync(absFile)) {
    fail(`Arquivo do nó '${node.id}' não existe: ${node.file}`);
  }
  if (!mapaMd.includes(node.id)) {
    fail(`Nó '${node.id}' ausente em docs/MAPA.md.`);
  }
  if (!mapaMd.includes(node.file)) {
    fail(`Caminho '${node.file}' do nó '${node.id}' ausente em docs/MAPA.md.`);
  }
}

for (const edge of mapa.edges) {
  if (!nodeIds.has(edge.from)) {
    fail(`Conexão referencia origem inexistente '${edge.from}'.`);
  }
  if (!nodeIds.has(edge.to)) {
    fail(`Conexão referencia destino inexistente '${edge.to}'.`);
  }
}

console.log(`OK: ${mapa.nodes.length} nós e ${mapa.edges.length} conexões verificadas em docs/MAPA.md e docs/mapa.json.`);
