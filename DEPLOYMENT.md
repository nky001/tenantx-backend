# AWS Lambda Deployment Guide

This guide covers deploying the TenantX backend to AWS Lambda with RDS PostgreSQL and Parameter Store.

## Architecture Overview

- **Compute**: AWS Lambda (Java 17 runtime)
- **Database**: Amazon RDS PostgreSQL / Supabase PostgresSQL
- **Configuration**: AWS Systems Manager Parameter Store
- **API Gateway**: REST API with custom domain (optional)
- **VPC**: Lambda in private subnets with NAT Gateway for internet access

## Prerequisites

1. **AWS CLI** configured with appropriate credentials
2. **SAM CLI** installed (`pip install aws-sam-cli`)
3. **Docker** installed (for local testing and building)
4. **Maven** 3.8+
5. **Java 17**

## AWS Resources Setup

### 1. Create VPC and Subnets

```bash
# Use the AWS Console or CloudFormation to create:
# - VPC with CIDR (e.g., 10.0.0.0/16)
# - Public subnets (2+) for NAT Gateway
# - Private subnets (2+) for Lambda and RDS
# - Internet Gateway and NAT Gateway
# - Route tables configured
```

### 2. Create RDS PostgreSQL Database

```bash
# Create RDS PostgreSQL instance
aws rds create-db-instance \
  --db-instance-identifier tenant-db-prod \
  --db-instance-class db.t4g.micro \
  --engine postgres \
  --engine-version 16.1 \
  --master-username tenantadmin \
  --master-user-password YOUR_SECURE_PASSWORD \
  --allocated-storage 20 \
  --vpc-security-group-ids sg-xxxxx \
  --db-subnet-group-name your-db-subnet-group \
  --backup-retention-period 7 \
  --multi-az false \
  --publicly-accessible false

# Get the endpoint
aws rds describe-db-instances \
  --db-instance-identifier tenant-db-prod \
  --query 'DBInstances[0].Endpoint.Address' \
  --output text
```

### 3. Configure AWS Parameter Store

Store all secrets and configuration in Parameter Store (using SecureString type):

```bash
# Database credentials
aws ssm put-parameter \
  --name /projects/tenant/db/url \
  --value "jdbc:postgresql://your-rds-endpoint:5432/tenant" \
  --type SecureString \
  --overwrite

aws ssm put-parameter \
  --name /projects/tenant/db/username \
  --value "tenantadmin" \
  --type SecureString \
  --overwrite

aws ssm put-parameter \
  --name /projects/tenant/db/password \
  --value "YOUR_SECURE_PASSWORD" \
  --type SecureString \
  --overwrite

# JWT secret (generate a secure 256-bit base64 string)
aws ssm put-parameter \
  --name /projects/tenant/jwt/secret \
  --value "YOUR_JWT_SECRET_BASE64" \
  --type SecureString \
  --overwrite

# SendGrid API Key (optional)
aws ssm put-parameter \
  --name /projects/tenant/sendgrid/api-key \
  --value "SG.xxxxx" \
  --type SecureString \
  --overwrite

# OAuth credentials (optional)
aws ssm put-parameter \
  --name /projects/tenant/oauth/google/client-id \
  --value "your-google-client-id" \
  --type SecureString \
  --overwrite

aws ssm put-parameter \
  --name /projects/tenant/oauth/github/client-id \
  --value "your-github-client-id" \
  --type SecureString \
  --overwrite

aws ssm put-parameter \
  --name /projects/tenant/oauth/github/client-secret \
  --value "your-github-client-secret" \
  --type SecureString \
  --overwrite
```

### 4. Create ECR Repository (Optional, for Docker images)

```bash
aws ecr create-repository \
  --repository-name tenantx-backend \
  --region us-east-1
```

## Deployment Steps

### Option 1: GitHub Actions CI/CD (Recommended for Teams)

The repository includes automated CI/CD pipelines using GitHub Actions:

#### Setup GitHub Secrets
Add these secrets to your GitHub repository (`Settings > Secrets and variables > Actions`):

```
AWS_ACCESS_KEY_ID          # AWS access key for production
AWS_SECRET_ACCESS_KEY      # AWS secret key for production
AWS_ACCESS_KEY_ID_STAGING  # AWS access key for staging (optional)
AWS_SECRET_ACCESS_KEY_STAGING # AWS secret key for staging (optional)
SONAR_TOKEN               # SonarCloud token for code quality (optional)
```

#### Automated Deployment Flow

1. **Push to `main` branch** → Automatic production deployment
2. **Push to `develop` branch** → Automatic staging deployment
3. **Pull requests** → Run tests and quality checks
4. **Feature branches** → Run build and test validation

#### Workflows Included

- **CI/CD Pipeline** (`.github/workflows/ci-cd.yml`):
  - Backend build and test
  - Frontend build
  - Security scanning with Trivy
  - Docker image build and ECR push
  - SAM deployment to AWS Lambda
  - Integration testing

- **Build & Test** (`.github/workflows/build-test.yml`):
  - Runs on feature branches and PRs
  - Backend unit tests with PostgreSQL
  - Frontend tests and linting

- **Code Quality** (`.github/workflows/code-quality.yml`):
  - SonarCloud analysis
  - CodeQL security scanning

- **Dependabot** (`.github/dependabot.yml`):
  - Automatic dependency updates

### Option 2: Manual Deployment with SAM CLI

1. **Build the application**:
```bash
mvn clean package -DskipTests
```

2. **Deploy with SAM**:
```bash
sam deploy \
  --template-file template.yaml \
  --stack-name tenantx-backend-dev \
  --capabilities CAPABILITY_IAM \
  --parameter-overrides \
    Stage=dev \
    VpcId=vpc-xxxxx \
    SubnetIds=subnet-xxxx,subnet-yyyy \
    RdsSecurityGroupId=sg-xxxxx \
  --region us-east-1
```

3. **Or use the deploy script**:
```bash
chmod +x deploy.sh
./deploy.sh dev
```

### Option 2: Using Docker + Lambda Container Image

1. **Build Docker image**:
```bash
docker build -t tenantx-backend:latest .
```

2. **Test locally with SAM**:
```bash
sam local start-api \
  --docker-network lambda-local \
  --parameter-overrides Stage=dev
```

3. **Push to ECR and deploy**:
```bash
# Authenticate Docker to ECR
aws ecr get-login-password --region us-east-1 | docker login --username AWS --password-stdin ACCOUNT_ID.dkr.ecr.us-east-1.amazonaws.com

# Tag and push
docker tag tenantx-backend:latest ACCOUNT_ID.dkr.ecr.us-east-1.amazonaws.com/tenantx-backend:latest
docker push ACCOUNT_ID.dkr.ecr.us-east-1.amazonaws.com/tenantx-backend:latest

# Update Lambda function
aws lambda update-function-code \
  --function-name tenantx-api-dev \
  --image-uri ACCOUNT_ID.dkr.ecr.us-east-1.amazonaws.com/tenantx-backend:latest
```

## Database Migrations

Run Flyway migrations after deployment:

1. **From local machine** (requires RDS accessible or VPN):
```bash
mvn flyway:migrate \
  -Dflyway.url=jdbc:postgresql://your-rds-endpoint:5432/tenant \
  -Dflyway.user=tenantadmin \
  -Dflyway.password=YOUR_PASSWORD
```

2. **Or create a one-time Lambda function** to run migrations from within VPC.

## Environment Variables

Lambda function uses these environment variables:

- `SPRING_PROFILES_ACTIVE=aws` (set by template.yaml)
- `AWS_REGION` (auto-set by Lambda)

All other config is loaded from Parameter Store via `AwsParameterStoreConfig`.

## Testing

### Local Testing with SAM

```bash
# Start local API
sam local start-api --env-vars env.json

# Test endpoint
curl http://localhost:3000/health
```

Create `env.json`:
```json
{
  "TenantApiFunction": {
    "SPRING_PROFILES_ACTIVE": "local",
    "DATABASE_URL": "jdbc:postgresql://localhost:5432/tenant",
    "DATABASE_USERNAME": "tenant",
    "DATABASE_PASSWORD": "tenant"
  }
}
```

### Invoke Lambda directly

```bash
sam local invoke TenantApiFunction -e events/api-gateway-proxy.json
```

## Monitoring and Logs

```bash
# View Lambda logs
sam logs --stack-name tenantx-backend-dev --tail

# Or use CloudWatch
aws logs tail /aws/lambda/tenantx-api-dev --follow
```

## Cost Optimization

- **Lambda**: Pay per request (first 1M requests/month free)
- **RDS**: Use `db.t4g.micro` for dev/staging (~$15/month)
- **NAT Gateway**: ~$32/month (consider VPC endpoints for cost savings)
- **Parameter Store**: Free for standard parameters

## Scaling Configuration

Lambda auto-scales, but you can set reserved concurrency:

```bash
aws lambda put-function-concurrency \
  --function-name tenantx-api-prod \
  --reserved-concurrent-executions 100
```

## Security Checklist

- ✅ RDS in private subnets with no public access
- ✅ Lambda in VPC with security groups
- ✅ All secrets in Parameter Store (SecureString)
- ✅ IAM roles with least privilege
- ✅ API Gateway with throttling enabled
- ✅ CORS configured for frontend domain only (in production)
- ✅ Database backups enabled (7-day retention)

## Troubleshooting

### Lambda timeout (30s limit)
- Increase `Timeout` in template.yaml (max 900s)
- Optimize database queries
- Add connection pooling settings

### Cold start issues
- Increase `MemorySize` (more memory = faster CPU)
- Use provisioned concurrency for critical endpoints
- Optimize Spring Boot startup with lazy initialization

### Database connection issues
- Verify Lambda security group can reach RDS
- Check RDS security group allows Lambda
- Verify Parameter Store has correct DB URL

### Parameter Store access denied
- Check Lambda IAM role has `ssm:GetParameter` permission
- Verify parameter paths match `/projects/tenant/*` prefix

## CI/CD Pipeline (Optional)

Use AWS CodePipeline + CodeBuild:

1. Create CodeBuild project with `buildspec.yml`
2. Connect to GitHub repository
3. Trigger on push to `main` branch
4. Build and deploy automatically

## Update Deployment

```bash
# Update code
mvn clean package -DskipTests

# Redeploy
sam deploy --stack-name tenantx-backend-dev --no-confirm-changeset
```

## Rollback

```bash
# List stack events
aws cloudformation describe-stack-events --stack-name tenantx-backend-dev

# Rollback to previous version
aws cloudformation cancel-update-stack --stack-name tenantx-backend-dev
```

## Production Considerations

1. **Custom Domain**: Use API Gateway custom domain with Route 53
2. **WAF**: Add AWS WAF for DDoS protection
3. **CloudFront**: Add CDN for static assets and caching
4. **Multi-AZ RDS**: Enable for high availability
5. **Read Replicas**: Add for read-heavy workloads
6. **Alerts**: Set up CloudWatch alarms for errors, latency, etc.

## Frontend Configuration

Update frontend `.env.production`:
```bash
NEXT_PUBLIC_API_URL=https://your-api-gateway-url.execute-api.us-east-1.amazonaws.com/prod
```

## Support

For issues or questions, check:
- CloudWatch Logs: `/aws/lambda/tenantx-api-{stage}`
- SAM CLI docs: https://docs.aws.amazon.com/serverless-application-model/
- Spring Boot on Lambda: https://github.com/awslabs/aws-serverless-java-container
