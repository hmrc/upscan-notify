/*
 * Copyright 2023 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.upscannotify.connector.aws

import org.mockito.Mockito.{verify, when}
import software.amazon.awssdk.auth.credentials.{AwsCredentials, AwsCredentialsProvider, AwsSessionCredentials, ContainerCredentialsProvider, StaticCredentialsProvider}
import software.amazon.awssdk.services.sts.StsClient
import software.amazon.awssdk.services.sts.model.GetCallerIdentityResponse
import uk.gov.hmrc.upscannotify.config.ServiceConfiguration
import uk.gov.hmrc.upscannotify.test.UnitSpec

class ProviderOfAWSCredentialsSpec extends UnitSpec:

  "ProviderOfAWSCredentials" should:
    "create BasicSessionCredentials if session token provided" in:
      val configuration = mock[ServiceConfiguration]
      when(configuration.accessKeyId)
        .thenReturn("KEY_ID")
      when(configuration.secretAccessKey)
        .thenReturn("ACCESS_KEY")
      when(configuration.sessionToken)
        .thenReturn(Some("SESSION_TOKEN"))

      val credentialsProvider = ProviderOfAwsCredentials(configuration, mock[StsClient]).get()
      credentialsProvider shouldBe a[StaticCredentialsProvider]
//                                                                                                .resolveCredentials()
      val credentials = credentialsProvider.resolveCredentials()
      credentials.accessKeyId                                         shouldBe "KEY_ID"
      credentials.secretAccessKey                                     shouldBe "ACCESS_KEY"
      credentials                                                     shouldBe a[AwsSessionCredentials]
      credentials.asInstanceOf[AwsSessionCredentials].sessionToken shouldBe "SESSION_TOKEN"


    "use ContainerCredentialsProvider if no session token provided" in:
      val configuration = mock[ServiceConfiguration]
      val stsClient = mock[StsClient]
      when(configuration.accessKeyId)
        .thenReturn("ACCESS-KEY-SHOULD-NOT-BE-USED")
      when(configuration.sessionToken)
        .thenReturn(None)
      when(stsClient.getCallerIdentity()).thenReturn(
        GetCallerIdentityResponse.builder()
                                 .arn("arn:aws:sts::123456789012:assumed-role/test-role/test-session")
                                 .build()
        )
      val provider = ProviderOfAwsCredentials(configuration, stsClient).get()
      provider shouldBe a[ContainerCredentialsProvider]

      verify(stsClient).getCallerIdentity()

