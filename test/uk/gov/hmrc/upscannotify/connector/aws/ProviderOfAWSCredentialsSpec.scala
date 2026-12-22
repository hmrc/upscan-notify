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

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{never, verify, when}
import play.api.Configuration
import play.api.libs.json.Json
import software.amazon.awssdk.auth.credentials.{AwsBasicCredentials, AwsSessionCredentials, ContainerCredentialsProvider, StaticCredentialsProvider}
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient
import software.amazon.awssdk.services.secretsmanager.model.{GetSecretValueRequest, GetSecretValueResponse}
import uk.gov.hmrc.upscannotify.config.PlayBasedServiceConfiguration
import uk.gov.hmrc.upscannotify.test.UnitSpec

import javax.inject.Provider

class ProviderOfAWSCredentialsSpec extends UnitSpec:

  private def configuration(values: (String, Any)*): PlayBasedServiceConfiguration =
    PlayBasedServiceConfiguration(Configuration.from(values.toMap))

  private def secretsProvider(client: SecretsManagerClient): Provider[SecretsManagerClient] =
    val provider = mock[Provider[SecretsManagerClient]]
    when(provider.get()).thenReturn(client)
    provider


  "ProviderOfAWSCredentials" when:
    "session token is provided" should:
      Seq(None, Some(false), Some(true)).foreach: flag =>
        s"create BasicSessionCredentials when 'useTaskPolicy' flag is $flag" in:
          val flagConfig          = flag.toSeq.map("aws.useTaskPolicy" -> _)
          val config              = configuration(flagConfig ++ Seq(
                                        "aws.accessKeyId" -> "KEY_ID",
                                        "aws.secretAccessKey" -> "ACCESS_KEY",
                                        "aws.sessionToken" -> "SESSION_TOKEN"
                                      ) *
                                    )
          val clientProvider      = secretsProvider(mock[SecretsManagerClient])

          val credentialsProvider = ProviderOfAwsCredentials(config, clientProvider).get()

          val credentials = credentialsProvider.resolveCredentials()
          credentials.accessKeyId                                         shouldBe "KEY_ID"
          credentials.secretAccessKey                                     shouldBe "ACCESS_KEY"
          credentials                                                     shouldBe a[AwsSessionCredentials]
          credentials.asInstanceOf[AwsSessionCredentials].sessionToken shouldBe "SESSION_TOKEN"

    "session token is not provided" should:
      Seq(None, Some(false)).foreach: flag =>
        s"create BasicAWSCredentials from Secrets Manager Access when 'useTaskPolicy' flag is $flag" in:
          val flagConfig     = flag.toSeq.map("aws.useTaskPolicy" -> _)
          val config         = configuration(flagConfig :+ "aws.secretArn" -> "environment-secret-arn" *)
          val client         = mock[SecretsManagerClient]
          val clientProvider = secretsProvider(client)

          val secretJson = Json.obj(
            "accessKeyId"     -> "SECRET_KEY_ID",
            "secretAccessKey" -> "SECRET_ACCESS_KEY"
          ).toString()

          when(client.getSecretValue(any[GetSecretValueRequest]))
            .thenReturn(GetSecretValueResponse.builder().secretString(secretJson).build())

          val credentialsProvider = ProviderOfAwsCredentials(config, clientProvider).get()
          credentialsProvider shouldBe a[StaticCredentialsProvider]
          val credentials = credentialsProvider.resolveCredentials()

          credentials                  shouldBe a[AwsBasicCredentials]
          credentials.accessKeyId      shouldBe "SECRET_KEY_ID"
          credentials.secretAccessKey  shouldBe "SECRET_ACCESS_KEY"

          verify(client).getSecretValue(any[GetSecretValueRequest])

      "use ContainerCredentials AWS config provider when 'useTaskPolicy' flag is enabled'" in :
        val config         = configuration("aws.useTaskPolicy" -> true)
        val clientProvider = mock[Provider[SecretsManagerClient]]

        ProviderOfAwsCredentials(config, clientProvider).get() shouldBe a[ContainerCredentialsProvider]
        verify(clientProvider, never()).get()

    "propagate failures retrieving the configured secret" in :
      val config  = configuration("aws.secretArn" -> "environment-secret-arn")
      val client  = mock[SecretsManagerClient]
      val failure = new IllegalStateException("Secrets Manager unavailable")
      when(client.getSecretValue(any[GetSecretValueRequest])).thenThrow(failure)

      val thrown = intercept[IllegalStateException]:
        ProviderOfAwsCredentials(config, secretsProvider(client)).get()
      thrown shouldBe failure

    "reject malformed secret contents" in :
      val config = configuration("aws.secretArn" -> "environment-secret-arn")
      val client = mock[SecretsManagerClient]
      when(client.getSecretValue(any[GetSecretValueRequest]))
        .thenReturn(GetSecretValueResponse.builder().secretString("""{"accessKeyId":"KEY_ID"}""").build())

      intercept[RuntimeException]:
        ProviderOfAwsCredentials(config, secretsProvider(client)).get()

    "reject a malformed container flag" in :
      val config         = configuration("aws.useTaskPolicy" -> "not-a-boolean")
      val clientProvider = mock[Provider[SecretsManagerClient]]

      intercept[RuntimeException]:
        ProviderOfAwsCredentials(config, clientProvider).get()
      verify(clientProvider, never()).get()