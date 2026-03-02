# Mock/Real API Switch - Quick Reference

## What Was Added

### 1. Service Architecture
```
BetfairApiService (interface)
    |
    +-- MockBetfairApiService (default)
    +-- RealBetfairApiService (optional)
```

### 2. Configuration Files
| File | Purpose |
|------|---------|
| `application.properties` | Default config (mock mode) |
| `application-prod.properties` | Production config (real API) |
| `BetfairServiceConfig.java` | Bean wiring logic |
| `RealBetfairApiService.java` | Real API implementation |

### 3. New Properties
```properties
# In application.properties
betfair.mock.enabled=true  # Default: use mock
betfair.mock.enabled=false # Use real API

# For real API mode
betfair.username=your_username
betfair.password=your_password
betfair.api-key=your_api_key
betfair.certificate-path=/path/to/cert
```

## Quick Start

### Use Mock API (Default)
```bash
# No configuration needed
./gradlew bootRun
```

### Use Real API
```bash
# Edit application.properties
betfair.mock.enabled=false
betfair.username=your_username
betfair.password=your_password
betfair.api-key=your_api_key

# Or use production profile
./gradlew bootRun --args='--spring.profiles.active=prod'
```

## How It Works

1. **Conditional Bean Wiring**
   - Spring reads `betfair.mock.enabled` property
   - If `true` → Injects `MockBetfairApiService`
   - If `false` → Injects `RealBetfairApiService`

2. **Auto-Switching in Controllers**
   - Controllers read `betfair.mock.enabled` at runtime
   - Automatically use mock or real session tokens
   - UI displays "TEST MODE" banner when in mock mode

3. **Zero Code Changes Required**
   - Just change property value
   - Restart application
   - Done!

## Testing

### Test Mock Mode
```bash
./gradlew bootRun
# Visit http://localhost:8080
# Login: admin/password
# Search for "detroit" or "freiburg"
# See yellow "TEST MODE" banner
```

### Test Real API Mode
```bash
# Set credentials in application.properties
betfair.mock.enabled=false
betfair.username=test_user
betfair.password=test_pass
betfair.api-key=test_key

./gradlew bootRun
# Login and search
# Real API calls made (or errors if credentials invalid)
# No "TEST MODE" banner
```

## Switching Modes

### Instant Switch (No Code Change)
```bash
# 1. Stop application (Ctrl+C)

# 2. Edit application.properties
#    Change: betfair.mock.enabled=true/false

# 3. Restart
./gradlew bootRun
```

### Using Profiles
```bash
# Mock mode (default)
./gradlew bootRun

# Real API mode with production profile
./gradlew bootRun --args='--spring.profiles.active=prod'
```

## Key Features

✅ **Zero Code Changes** - Just change a property
✅ **Safe Defaults** - Mock mode by default
✅ **Runtime Detection** - UI shows current mode
✅ **Profile Support** - Easy dev/prod switching
✅ **Conditional Beans** - Only load what you need

## Files Modified/Created

### Created:
- `RealBetfairApiService.java` - Real API implementation
- `BetfairServiceConfig.java` - Service switching logic
- `application-prod.properties` - Production config
- `API_CONFIG.md` - Detailed API configuration guide
- `MOCK_REAL_API_SWITCH.md` - This file

### Modified:
- `application.properties` - Added mock/real switch
- `MainController.java` - Auto-detect mode
- `DEV_GUIDE.md` - Added API configuration section

## Next Steps

### For Development
1. Keep using **mock mode** by default
2. Focus on UI/UX improvements
3. Add more mock test data as needed

### For Production
1. Get real Betfair credentials
2. Configure SSL certificates
3. Test with real API
4. Deploy with production profile

### To Complete Real API Implementation
The `RealBetfairApiService.java` has the structure but needs:
- Complete JSON parsing for Betfair API responses
- Error handling for API failures
- SSL certificate configuration
- Session management for token refresh

See `API_CONFIG.md` for detailed implementation guide.

## Troubleshooting

### Real API Returns Nothing
- Verify `betfair.mock.enabled=false`
- Check credentials are correct
- Ensure certificate path is absolute
- Check Betfair API status

### Mock Mode Not Working
- Check `betfair.mock.enabled=true`
- Restart application
- Look for startup errors in console

### Switch Doesn't Apply
- Stop application completely
- Verify property spelling (exact: `betfair.mock.enabled`)
- Check properties file location
- Restart with clean build: `./gradlew clean bootRun`

## Documentation

- **This File**: Quick reference for switching modes
- **API_CONFIG.md**: Detailed Betfair API setup
- **DEV_GUIDE.md**: Development workflow guide
- **application.properties**: Default configuration
- **application-prod.properties**: Production configuration
