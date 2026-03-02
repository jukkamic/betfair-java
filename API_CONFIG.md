# Betfair API Configuration Guide

## Overview
This application supports two modes for Betfair API integration:
1. **Mock Mode** - Uses simulated data (default, no credentials needed)
2. **Real API Mode** - Connects to actual Betfair API

## Quick Start

### Mock Mode (Default)
No configuration needed! Just run:
```bash
./gradlew bootRun
```

**Search Terms That Work:**
- `detroit` - Returns Detroit sports events
- `freiburg` - Returns Freiburg football events

### Real API Mode
Requires Betfair credentials:
```bash
# Edit application.properties
betfair.mock.enabled=false
betfair.username=your_username
betfair.password=your_password
betfair.api-key=your_api_key
```

## Configuration Options

### application.properties
```properties
# Mock Mode (default)
betfair.mock.enabled=true

# Real API Mode
betfair.mock.enabled=false
betfair.username=your_betfair_username
betfair.password=your_betfair_password
betfair.api-key=your_betfair_api_key
betfair.certificate-path=/path/to/ssl
```

### application-prod.properties
Production-ready configuration using PostgreSQL:
```bash
./gradlew bootRun --args='--spring.profiles.active=prod'
```

## Service Architecture

```
BetfairApiService (interface)
    |
    +-- MockBetfairApiService (default)
    |    |
    |    +-- Returns mock data for development
    |    +-- No network calls
    |    +-- No credentials needed
    |
    +-- RealBetfairApiService
         |
         +-- Connects to actual Betfair API
         +-- Requires credentials & certificates
         +-- Makes real HTTP requests
```

## Getting Betfair Credentials

1. **Create Betfair Account**
   - Sign up at [betfair.com](https://www.betfair.com)

2. **Generate API Key**
   - Go to "My Account" → "Developer Program"
   - Create a new application key

3. **Generate SSL Certificates**
   - Follow [Betfair Non-Interactive Login Guide](https://betfair-developer-docs.atlassian.net/wiki/spaces/1smk3cen4v3lu3yomq5qye0ni/pages/2687915/Non-Interactive+bot+login)
   ```bash
   openssl genrsa -out client-2048.key 2048
   # Edit /usr/lib/ssl/openssl.cnf as per documentation
   openssl req -new -config /usr/lib/ssl/openssl.cnf -key client-2048.key -out client-2048.csr
   openssl x509 -req -days 365 -in client-2048.csr -signkey client-2048.key -out client-2048.crt
   ```

4. **Upload Certificate**
   - Upload `client-2048.crt` to Betfair "My Security" → "Automated Access"

## Switching Between Modes

### Method 1: Edit application.properties
```properties
# Switch to Real API
betfair.mock.enabled=false

# Switch back to Mock
betfair.mock.enabled=true
```

### Method 2: Use Profiles
```bash
# Production with Real API
./gradlew bootRun --args='--spring.profiles.active=prod'

# Integration test with Real API
./gradlew bootRun --args='--spring.profiles.active=int'

# Development with Mock API (default)
./gradlew bootRun
```

## Testing

### Test Mock Mode
```bash
# No config needed
./gradlew bootRun
# Visit http://localhost:8080
# Search for "detroit" or "freiburg"
```

### Test Real API Mode
```bash
# Set credentials in application.properties or environment
export BETFAIR_USERNAME=your_username
export BETFAIR_PASSWORD=your_password
export BETFAIR_API_KEY=your_api_key

# Run with production profile
./gradlew bootRun --args='--spring.profiles.active=prod'
```

## Development Tips

### Use Mock Mode for:
- ✅ Frontend development
- ✅ Template changes
- ✅ UI/UX testing
- ✅ Demo purposes

### Use Real API Mode for:
- ✅ Backend testing
- ✅ Integration testing
- ✅ Production deployment
- ✅ Real data validation

## Troubleshooting

### Real API Returns Empty Results
- Check credentials are correct
- Verify certificate is uploaded to Betfair
- Check API quota/limits
- Verify network connectivity

### Switch Doesn't Work
- Stop application completely
- Check for typos in property name
- Verify properties file is in correct location
- Look for startup logs in console

### Certificate Issues
- Ensure certificate path is absolute
- Check file permissions
- Verify certificate hasn't expired
- Make sure certificate matches the one uploaded to Betfair

## Security Notes

### Never Commit Credentials
- **DO NOT** commit `application.properties` with real credentials
- Use environment variables in production
- Consider using a secrets manager

### Recommended Workflow
```bash
# 1. Create application-local.properties (gitignored)
betfair.mock.enabled=false
betfair.username=${BETFAIR_USERNAME}
betfair.password=${BETFAIR_PASSWORD}
betfair.api-key=${BETFAIR_API_KEY}

# 2. Add to .gitignore
application-local.properties

# 3. Run with local profile
./gradlew bootRun --args='--spring.profiles.active=local'
```
