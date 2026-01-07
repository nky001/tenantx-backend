#!/bin/bash

# Deploy script for AWS Lambda
# Usage: ./deploy.sh [dev|staging|prod]

set -e

STAGE=${1:-dev}
REGION=${AWS_REGION:-us-east-1}
STACK_NAME="tenantx-backend-${STAGE}"

echo "Deploying TenantX Backend to AWS Lambda..."
echo "Stage: ${STAGE}"
echo "Region: ${REGION}"
echo ""

# Build the application
echo "Building application..."
mvn clean package -DskipTests

# Deploy using SAM
echo "Deploying with SAM..."
sam deploy \
  --template-file template.yaml \
  --stack-name ${STACK_NAME} \
  --capabilities CAPABILITY_IAM \
  --region ${REGION} \
  --parameter-overrides Stage=${STAGE} \
  --no-fail-on-empty-changeset

# Get the API endpoint
API_URL=$(aws cloudformation describe-stacks \
  --stack-name ${STACK_NAME} \
  --query 'Stacks[0].Outputs[?OutputKey==`TenantApiUrl`].OutputValue' \
  --output text \
  --region ${REGION})

echo ""
echo "Deployment complete!"
echo "API Endpoint: ${API_URL}"
echo "Note: URL contains AWS account ID - avoid sharing publicly"
echo ""
echo "Next steps:"
echo "1. Set up AWS Parameter Store parameters (see DEPLOYMENT.md)"
echo "2. Configure RDS PostgreSQL database"
echo "3. Run Flyway migrations"
echo "4. Update frontend API_URL to: ${API_URL}"
