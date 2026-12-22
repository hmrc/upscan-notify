# upscan-notify

Microservice for notifying services that requested upload of files created externally to HMRC estate, namely from members of the public.
This is not intended to be used for transfer of files from one HMRC service to another, for this you need to intergrate
directly with the file transfer service.

[ ![Download](https://api.bintray.com/packages/hmrc/releases/upscan-notify/images/download.svg) ](https://bintray.com/hmrc/releases/upscan-notify/_latestVersion)

# Running locally


In order to run the service against one of HMRC accounts (labs, live) it's needed to have an AWS accounts with proper
role. See [UpScan Accounts/roles](https://github.com/hmrc/aws-users/blob/master/AccountLinks.md)
for proper details.

Prerequisites:
- AWS accounts with proper roles setup, i.e, `RoleUpscanEngineer`, `[platops_engineer, platform_member, upscan_engineer]`
- Proper AWS credential configuration set up according to this document [aws-credential-configuration](https://github.com/hmrc/aws-users), with the credentials below:
```
[upscan-service-prototypes-engineer]
source_profile = webops-users
aws_access_key_id = YOUR_ACCESS_KEY_HERE
aws_secret_access_key = YOUR_SECRET_KEY_HERE
output = json
region = eu-west-2
mfa_serial = arn:aws:iam::638924580364:mfa/your.username
role_arn = arn:aws:iam::063874132475:role/RoleUpscanEngineer

[webops-users]
aws_access_key_id = YOUR_ACCESS_KEY_HERE
aws_secret_access_key = YOUR_SECRET_KEY_HERE
mfa_serial = arn:aws:iam::638924580364:mfa/your.username
region = eu-west-2
role_arn = arn:aws:iam::063874132475:role/RoleUpscanEngineer
```
- Working AWS MFA authentication
- Install botocore and awscli python modules locally:

```
sudo pip install botocore
sudo pip install awscli
```

In order to run the app against lab environment it's neeeded to run the following commands:
```
export AWS_DEFAULT_PROFILE=name_of_proper_profile_in_dot_aws_credentials_file
./aws-profile sbt
```
These commands will give you an access to SBT shell where you can run the service using 'run' or 'start' commands.

The `aws-profile` script exports the profile's credentials. When it exports an
`AWS_SESSION_TOKEN`, the service uses those session credentials in preference
to the deployment credential modes of either from AWS secret manager or via
a task policy from the container. Profiles without a session token environment
var set do not select the local session-credential path.

### AWS credentials in deployed environments

By default, or when `aws.useTaskPolicy` is `false`, the service reads
the AWS access key and secret from Secrets Manager using the environment's
`aws.secretArn`. Set `aws.useTaskPolicy` to `true` to use the AWS
container credentials provider to fetch an IAM permissions profile in 
the deployed environment instead.

### Integrating with Upscan

When integrating with Upscan, your service **must return a 2xx HTTP response** to the callback URL once a callback request is received.  
Any non-2xx response (for example, 4xx or 5xx) will be treated as a failure, and may trigger alerts.  
A 2xx response indicates that your service has successfully received the callback notification.

### Tests
Upscan service has end-to-end acceptance tests which can be found in https://github.com/hmrc/upscan-acceptance-tests repository

### License
This code is open source software licensed under the [Apache 2.0 License]("http://www.apache.org/licenses/LICENSE-2.0.html")
