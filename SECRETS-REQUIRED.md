# GitHub Secrets Configuration Required

⚠️ **IMPORTANT:** Set these secrets in your GitHub repository before CI/CD will work!

## How to Add Secrets
1. Go to your repo on GitHub
2. Settings → Secrets and variables → Actions
3. Click "New repository secret"
4. Add each secret below

## Required Secrets for Production Deployment

### AWS Credentials (Main Branch)
```
AWS_ACCESS_KEY_ID
AWS_SECRET_ACCESS_KEY
```

### AWS Credentials (Staging - Develop Branch)
```
AWS_ACCESS_KEY_ID_STAGING
AWS_SECRET_ACCESS_KEY_STAGING
```

## Optional Secrets

### SonarCloud (Code Quality Analysis)
```
SONAR_TOKEN
```
**Note:** Without this, the SonarCloud job will fail. Either:
- Add the secret to enable SonarCloud analysis
- OR remove the `sonarcloud` job from `.github/workflows/code-quality.yml`

## AWS Systems Manager Parameter Store Configuration

All secrets are stored in **ONE JSON parameter** at: `/projects/tenant`

### Create the Parameter:

```bash
aws ssm put-parameter \
  --name /projects/tenant \
  --type SecureString \
  --value '{
    "db": {
      "url": "jdbc:postgresql://your-rds-endpoint:5432/tenant",
      "username": "tenant_prod",
      "password": "your-secure-database-password"
    },
    "jwt": {
      "secret": "your-256-bit-base64-encoded-jwt-secret"
    },
    "email": {
      "from": "noreply@yourapp.com",
      "sendgrid-api-key": "SG.xxxxxxxxxxxxx",
      "frontend-url": "https://your-frontend-domain.com"
    },
    "oauth": {
      "google": {
        "client-id": "your-google-oauth-client-id.apps.googleusercontent.com"
      },
      "github": {
        "client-id": "your-github-oauth-client-id",
        "client-secret": "your-github-oauth-client-secret"
      }
    },
    "cors": {
      "allowed-origins": "https://your-frontend-domain.com"
    }
  }'
```

### Update the Parameter (if needed):

```bash
aws ssm put-parameter \
  --name /projects/tenant \
  --type SecureString \
  --value '{ ... }' \
  --overwrite
```

### Verify the Parameter:

```bash
aws ssm get-parameter \
  --name /projects/tenant \
  --with-decryption \
  --query 'Parameter.Value' \
  --output text | jq .
```

## AWS Infrastructure Requirements

**✅ SIMPLIFIED: No VPC required!** Lambda runs outside VPC for cost savings.

### What You Need:
1. **ECR Repositories** (created automatically on first deploy)
2. **Parameter Store** `/projects/tenant` (you already did this)
3. **External Database** (see cost-effective options below)

### Cost-Effective Database Options:

#### **🟢 FREE Tiers (Recommended):**
```bash
# Option 1: Supabase (PostgreSQL)
# - 500MB database, 50MB file storage
# - No credit card required
# - Connection: postgresql://[user]:[pass]@[host]:5432/postgres

# Option 2: PlanetScale (MySQL)  
# - 1 database, 1GB storage
# - No credit card required
# - Connection: mysql://[user]:[pass]@[host]/[db]

# Option 3: Neon (PostgreSQL)
# - 512MB storage, 100 hours compute
# - No credit card required
# - Serverless PostgreSQL
```

#### **🔵 Low-Cost Paid Options:**
```bash
# Railway PostgreSQL: ~$5/month
# DigitalOcean PostgreSQL: ~$12/month  
# AWS RDS: ~$15/month (db.t4g.micro)
```

### Update Parameter Store:
```bash
# For Supabase/PlanetScale/etc:
aws ssm put-parameter \
  --name /projects/tenant \
  --type SecureString \
  --value '{
    "db": {
      "url": "postgresql://user:pass@host:5432/dbname",
      "username": "user", 
      "password": "pass"
    },
    "jwt": {
      "secret": "your-jwt-secret"
    }
  }'
```

4. **IAM Permissions**
   Lambda execution role needs:
   - `ssm:GetParameter` for `/projects/tenant`
   - Internet access (no VPC needed)

## Deployment Command

**Simplified!** No VPC parameters needed:
```bash
sam deploy \
  --parameter-overrides \
    Environment=prod \
    ImageUri=your-ecr-image-uri
```

## Testing Locally

Create a `.env` file (already gitignored):
```bash
cp .env.example .env
# Edit .env with your local values
```

**Never commit `.env` file!** ✅ Already in `.gitignore`
