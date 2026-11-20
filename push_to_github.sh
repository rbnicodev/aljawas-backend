#!/bin/bash

# OAuth2 MVP - GitHub Push Script
# This script pushes all branches and tags to GitHub

echo "╔════════════════════════════════════════════════════════════════╗"
echo "║          🚀 Aljawas Backend - GitHub Push Script 🚀          ║"
echo "╚════════════════════════════════════════════════════════════════╝"
echo ""

# Check if remote exists
if ! git remote get-url origin &>/dev/null; then
    echo "❌ Error: Git remote 'origin' not found"
    exit 1
fi

echo "📍 Remote URL: $(git remote get-url origin)"
echo ""

# Try to push without credentials (will fail if not authenticated)
echo "⏳ Pushing develop branch..."
if git push origin develop 2>&1 | grep -q "fatal: could not read"; then
    echo ""
    echo "❌ Authentication required!"
    echo ""
    echo "Choose one of these options:"
    echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
    echo ""
    echo "Option 1: Personal Access Token (Recommended)"
    echo "   git push https://TOKEN@github.com/rbnicodev/aljawas-backend.git develop"
    echo ""
    echo "Option 2: SSH (Secure)"
    echo "   ssh-keygen -t ed25519 -f ~/.ssh/id_ed25519 -N ''"
    echo "   git remote set-url origin git@github.com:rbnicodev/aljawas-backend.git"
    echo "   git push origin develop"
    echo ""
    echo "Option 3: Git credential helper (Cache)"
    echo "   git config --global credential.helper cache"
    echo "   git push origin develop"
    echo ""
    exit 1
else
    echo "✅ develop branch pushed"
fi

echo "⏳ Pushing feature/oauth-authentication branch..."
if git push origin feature/oauth-authentication; then
    echo "✅ feature/oauth-authentication branch pushed"
else
    echo "⚠️ Could not push feature/oauth-authentication"
fi

echo "⏳ Pushing v0.1.0-oauth-mvp tag..."
if git push origin v0.1.0-oauth-mvp; then
    echo "✅ v0.1.0-oauth-mvp tag pushed"
else
    echo "⚠️ Could not push v0.1.0-oauth-mvp tag"
fi

echo ""
echo "╔════════════════════════════════════════════════════════════════╗"
echo "║                   ✅ All pushes completed!                     ║"
echo "║                                                                ║"
echo "║      Verify at: https://github.com/rbnicodev/aljawas-backend  ║"
echo "╚════════════════════════════════════════════════════════════════╝"
