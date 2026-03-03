#!/bin/bash
# This script runs the app with hot reload enabled and the 'int' profile
# - Uses real Betfair API (integration mode)
# - Changes to Java files will trigger a restart
# - Changes to static resources/templates will reload without restart

./gradlew bootRun --args='--spring.devtools.restart.enabled=true --spring.profiles.active=int'
#./gradlew bootRun --args='-spring.profiles.active=int'