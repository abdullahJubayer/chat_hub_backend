#!/usr/bin/env bash
set -euo pipefail

if [ ! -f ".env" ]; then
  echo ".env file not found. Copy .env.example to .env and edit values." >&2
  exit 1
fi

# Export all variables defined in .env into the current shell
set -a
. ./.env
set +a

echo "Environment variables loaded from .env"
