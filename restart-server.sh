#!/bin/bash

# Script to cleanly restart the Betfair server
# This kills all related processes and starts fresh with updated code

# Load environment variables from .env file
if [ -f .env ]; then
    export $(cat .env | grep -v '^#' | xargs)
    echo "Environment variables loaded from .env"
else
    echo "Warning: .env file not found"
fi

echo "=========================================="
echo "Restarting Betfair server..."
echo "=========================================="

# Kill all processes
./kill-server.sh

# Clean build to ensure updated code is compiled
echo ""
echo "Cleaning and rebuilding..."
./gradlew clean --no-daemon --quiet

# Start the server with int profile
echo ""
echo "Starting server with 'int' profile..."
# Use SPRING_PROFILES_ACTIVE environment variable to set the profile
SPRING_PROFILES_ACTIVE=int nohup ./gradlew bootRun --no-daemon > /tmp/betfair-server.log 2>&1 &
SERVER_PID=$!

echo ""
echo "=========================================="
echo "Server starting with PID: $SERVER_PID"
echo "=========================================="
echo ""
echo "Wait ~30 seconds for server to fully start, then monitor logs:"
echo "  tail -f /tmp/betfair-server.log"
echo ""
echo "Or check status:"
echo "  tail -20 /tmp/betfair-server.log"