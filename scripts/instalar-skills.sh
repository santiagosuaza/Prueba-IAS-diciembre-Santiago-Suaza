#!/usr/bin/env bash
# Copia _claude/ a .claude/ (Git Bash / WSL).
set -e
RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
mkdir -p "$RAIZ/.claude" && cp -r "$RAIZ/_claude/." "$RAIZ/.claude/"
echo "Skills instalados:"; ls "$RAIZ/.claude/skills"
