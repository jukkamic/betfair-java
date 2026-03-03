#!/bin/bash

# Script to kill all Betfair server related processes
# This ensures a clean restart with updated code

echo "=========================================="
echo "Killing all Betfair server processes..."
echo "=========================================="

# Kill Gradle processes
echo "Stopping Gradle processes..."
pkill -f 'gradlew bootRun'
pkill -f 'gradle'
pkill -f 'daemon.gradle'

# Kill Java processes related to betfair-api-bot
echo "Stopping Java processes..."
pkill -f 'betfair-api-bot'
pkill -f 'BetfairApplication'

# Kill anything running on port 8080
echo "Stopping processes on port 8080..."
fuser -k 8080/tcp 2>/dev/null || true

# Wait a moment for processes to terminate
sleep 2

# Verify processes are killed
echo ""
echo "Checking for remaining processes..."
if pgrep -f 'betfair-api-bot' > /dev/null; then
    echo "WARNING: Some betfair-api-bot processes still running"
    ps aux | grep 'betfair-api-bot' | grep -v grep
else
    echo "✓ All betfair-api-bot processes stopped"
fi

if pgrep -f 'gradlew bootRun' > /dev/null; then
    echo "WARNING: Some Gradle processes still running"
    ps aux | grep 'gradlew bootRun' | grep -v grep
else
    echo "✓ All Gradle processes stopped"
fi

echo ""
echo "=========================================="
echo "All processes killed. Ready to restart."
echo "=========================================="
echo ""
echo "To restart the server, run:"
echo "  nohup ./gradlew bootRun --no-daemon > /tmp/betfair-server.log 2>&1 &"
echo ""
echo "To monitor logs:"
echo "  tail -f /tmp/betfair-server.log"