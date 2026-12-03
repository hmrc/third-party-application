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

package uk.gov.hmrc.apiplatform.modules.submissions.repositories

import javax.inject.{Inject, Singleton}
import scala.collection.immutable.ListMap
import scala.collection.mutable
import scala.concurrent.{ExecutionContext, Future}

import cats.data.NonEmptyList
import cats.syntax.all.*

import uk.gov.hmrc.apiplatform.modules.submissions.domain.models.*
import uk.gov.hmrc.apiplatform.modules.submissions.domain.models.AskWhen.Context.Keys

@Singleton
class QuestionnaireDAO @Inject() (implicit ec: ExecutionContext) {
  private val store: mutable.Map[Questionnaire.Id, Questionnaire] = mutable.Map()

  import QuestionnaireDAO.Questionnaires.*

  allIndividualQuestionnaires.map(q => store.put(q.id, q))

  // N.B. Using futures even though not necessary as it mixes better AND means any move to an actual Mongo collection is proof against lots of change

  def fetch(id: Questionnaire.Id): Future[Option[Questionnaire]] = store.get(id).pure[Future]

  def fetchActiveGroupsOfQuestionnaires(): Future[NonEmptyList[GroupOfQuestionnaires]] = activeQuestionnaireGroupings.pure[Future]
}

object QuestionnaireDAO {

  // *** Note - change this if the application name question changes. ***
  val questionIdsOfInterest = QuestionIdsOfInterest(
    applicationNameId = Questionnaires.CustomersAuthorisingYourSoftware.question2.id,
    privacyPolicyId = Questionnaires.CustomersAuthorisingYourSoftware.question4.id,
    privacyPolicyUrlId = Questionnaires.CustomersAuthorisingYourSoftware.question5.id,
    termsAndConditionsId = Questionnaires.CustomersAuthorisingYourSoftware.question6.id,
    termsAndConditionsUrlId = Questionnaires.CustomersAuthorisingYourSoftware.question7.id,
    organisationUrlId = Questionnaires.OrganisationDetails.question1.id,
    responsibleIndividualIsRequesterId = Questionnaires.OrganisationDetails.questionRI1.id,
    responsibleIndividualNameId = Questionnaires.OrganisationDetails.questionRI2.id,
    responsibleIndividualEmailId = Questionnaires.OrganisationDetails.questionRI3.id,
    identifyYourOrganisationId = Questionnaires.OrganisationDetails.question2.id,
    serverLocationsId = Questionnaires.CustomersAuthorisingYourSoftware.question3.id
  )

  object Questionnaires {

    object OrganisationDetails {

      val questionRI1 = Question.YesNoQuestion(
        Question.Id("99d9362d-e365-4af1-aa46-88e95f9858f7"),
        Wording("Are you the individual responsible for the software in your organisation?"),
        statement = Statement(
          StatementText("As the responsible individual you:"),
          StatementBullets(
            CompoundFragment(
              StatementText("ensure your software conforms to the "),
              StatementLink("terms of use (opens in new tab)", "/api-documentation/docs/terms-of-use")
            ),
            CompoundFragment(
              StatementText("understand the "),
              StatementLink("consequences of not conforming to the terms of use (opens in new tab)", "/api-documentation/docs/terms-of-use")
            )
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo("Select Yes if you are the individual responsible for the software in your organisation").some
      )

      val questionRI2 = Question.TextQuestion(
        Question.Id("36b7e670-83fc-4b31-8f85-4d3394908495"),
        Wording("Who is responsible for the software in your organisation?"),
        statement = None,
        label = Question.Label("First and last name").some,
        errorInfo = ErrorInfo("Enter a first and last name", "First and last name cannot be blank").some
      )

      val questionRI3 = Question.TextQuestion(
        Question.Id("fb9b8036-cc88-4f4e-ad84-c02caa4cebae"),
        Wording("Give us the email address of the individual responsible for the software"),
        statement = None,
        afterStatement = Statement(
          StatementText("The responsible individual must verify before you can agree to our terms of use. We will send them a verification link.")
        ).some,
        label = Question.Label("Email address").some,
        hintText = StatementText("Cannot be a shared mailbox").some,
        validation = TextValidation.Email.some,
        errorInfo = ErrorInfo("Enter an email address in the correct format, like yourname@example.com", "Email address cannot be blank").some
      )

      val question1 = Question.TextQuestion(
        Question.Id("b9dbf0a5-e72b-4c89-a735-26f0858ca6cc"),
        Wording("What is your organisation’s URL?"),
        statement = None,
        hintText = StatementText("For example https://example.com").some,
        absence = ("My organisation doesn't have a website", Mark.Fail).some,
        validation = TextValidation.Url.some,
        errorInfo = ErrorInfo("Enter a URL in the correct format, like https://example.com", "Enter a URL in the correct format, like https://example.com").some
      )

      val question2 = Question.ChooseOneOfQuestion(
        Question.Id("cbdf264f-be39-4638-92ff-6ecd2259c662"),
        Wording("Identify your organisation"),
        statement = Statement(
          StatementText("Provide evidence that you or your organisation is officially registered in the UK. Choose one option.")
        ).some,
        marking = ListMap(
          (PossibleAnswer("Unique Taxpayer Reference (UTR)")                                 -> Mark.Pass),
          (PossibleAnswer("VAT registration number")                                         -> Mark.Pass),
          (PossibleAnswer("Corporation Tax Unique Taxpayer Reference (UTR)")                 -> Mark.Pass),
          (PossibleAnswer("PAYE reference")                                                  -> Mark.Pass),
          (PossibleAnswer("My organisation is in the UK and doesn't have any of these")      -> Mark.Pass),
          (PossibleAnswer("My organisation is outside the UK and doesn't have any of these") -> Mark.Warn)
        ),
        errorInfo = ErrorInfo("Select a way to identify your organisation").some
      )

      val question2a = Question.TextQuestion(
        Question.Id("4e148791-1a07-4f28-8fe4-ba3e18cdc118"),
        Wording("What is your company registration number?"),
        statement = Statement(
          CompoundFragment(
            StatementText("You can "),
            StatementLink("search Companies House for your company registration number (opens in new tab)", "https://find-and-update.company-information.service.gov.uk/"),
            StatementText(".")
          )
        ).some,
        hintText = StatementText("It is 8 characters. For example, 01234567 or AC012345.").some,
        absence = Tuple2("My organisation doesn't have a company registration", Mark.Fail).some,
        errorInfo = ErrorInfo("Your company registration number cannot be blank", "Enter your company registration number, like 01234567").some
      )

      val question2b = Question.TextQuestion(
        Question.Id("55da0b97-178c-45b5-a139-b61ad7b9ca84"),
        Wording("What is your Self Assessment Unique Taxpayer Reference?"),
        statement = None,
        hintText =
          CompoundFragment(
            StatementText("This is 10 numbers, for example 1234567890. It will be on tax returns and other letters about Self Assessment. It may be called ‘reference’, ‘UTR’ or ‘official use’. You can "),
            StatementLink("find a lost UTR number (opens in new tab)", "https://www.gov.uk/find-lost-utr-number"),
            StatementText(".")
          ).some,
        errorInfo = ErrorInfo("Your Self Assessment Unique Taxpayer Reference cannot be blank", "Enter your Self Assessment Unique Taxpayer Reference, like 1234567890").some
      )

      val question2c = Question.TextQuestion(
        Question.Id("dd12fd8b-907b-4ba1-95d3-ef6317f36199"),
        Wording("What is your company’s VAT registration number?"),
        statement = None,
        hintText = StatementText(
          "This is 9 numbers, sometimes with ‘GB’ at the start, for example 123456789 or GB123456789. You can find it on your company’s VAT registration certificate."
        ).some,
        errorInfo = ErrorInfo("Your company's VAT registration number cannot be blank", "Enter your company's VAT registration number, like 123456789").some
      )

      val question2d = Question.TextQuestion(
        Question.Id("6be23951-ac69-47bf-aa56-86d3d690ee0b"),
        Wording("What is your Corporation Tax Unique Taxpayer Reference?"),
        statement = None,
        hintText =
          CompoundFragment(
            StatementText("This is 10 numbers, for example 1234567890. It will be on tax returns and other letters about Corporation Tax. It may be called ‘reference’, ‘UTR’ or ‘official use’. You can "),
            StatementLink("find a lost UTR number (opens in new tab)", "https://www.gov.uk/find-lost-utr-number"),
            StatementText(".")
          ).some,
        errorInfo = ErrorInfo("Your Corporation Tax Unique Taxpayer Reference cannot be blank", "Enter your Corporation Tax Unique Taxpayer Reference, like 1234567890").some
      )

      val question2e = Question.TextQuestion(
        Question.Id("a143760e-72f3-423b-a6b4-558db37a3453"),
        Wording("What is your company’s employer PAYE reference?"),
        statement = None,
        hintText = StatementText(
          "This is a 3 digit tax office number, a forward slash, and a tax office employer reference, like 123/AB456. It may be called ‘Employer PAYE reference’ or ‘PAYE reference’. It will be on your P60."
        ).some,
        errorInfo = ErrorInfo("Your company's employer PAYE reference number cannot be blank", "Enter your company's employer PAYE reference number, like 123/AB456").some
      )

      val question3 = Question.AcknowledgementOnly(
        Question.Id("a12f314e-bc12-4e0d-87ba-1326acb31008"),
        Wording("Provide evidence of your organisation’s registration"),
        statement = Statement(
          StatementText("You will need to provide evidence that your organisation is officially registered in a country outside of the UK."),
          StatementText("You will be asked for a digital copy of the official registration document.")
        ).some
      )

      val questionnaire = Questionnaire(
        id = Questionnaire.Id("ac69b129-524a-4d10-89a5-7bfa46ed95c7"),
        label = Questionnaire.Label("Organisation details"),
        questions = NonEmptyList.of(
          QuestionItem(questionRI1),
          QuestionItem(questionRI2, AskWhen.AskWhenAnswer(questionRI1, "No")),
          QuestionItem(questionRI3, AskWhen.AskWhenAnswer(questionRI1, "No")),
          QuestionItem(question1),
          QuestionItem(question2),
          QuestionItem(question2a, AskWhen.AskWhenAnswer(question2, "My organisation is in the UK and doesn't have any of these")),
          QuestionItem(question2b, AskWhen.AskWhenAnswer(question2, "Unique Taxpayer Reference (UTR)")),
          QuestionItem(question2c, AskWhen.AskWhenAnswer(question2, "VAT registration number")),
          QuestionItem(question2d, AskWhen.AskWhenAnswer(question2, "Corporation Tax Unique Taxpayer Reference (UTR)")),
          QuestionItem(question2e, AskWhen.AskWhenAnswer(question2, "PAYE reference")),
          QuestionItem(question3, AskWhen.AskWhenAnswer(question2, "My organisation is outside the UK and doesn't have any of these"))
        )
      )
    }

    object DevelopmentPractices {

      val question1 = Question.YesNoQuestion(
        Question.Id("653d2ee4-09cf-46a0-bc73-350a385ae860"),
        Wording("Do your development practices follow our guidance?"),
        statement = Statement(
          CompoundFragment(
            StatementText("You must develop your software following our "),
            StatementLink("development practices (opens in new tab)", "https://developer.service.hmrc.gov.uk/api-documentation/docs/development-practices"),
            StatementText(".")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Warn,
        errorInfo = ErrorInfo("Select yes if your development practices follow our guidance").some
      )

      val question2 = Question.YesNoQuestion(
        id = Question.Id("6139f57d-36ab-4338-85b3-a2079d6cf376"),
        wording = Wording("Does your error handling meet our specification?"),
        statement = Statement(
          CompoundFragment(
            StatementText("You must comply with our "),
            StatementLink("error handling specification (opens in new tab)", "https://developer.service.hmrc.gov.uk/api-documentation/docs/reference-guide#errors"),
            StatementText(".")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Fail,
        errorInfo = ErrorInfo("Select yes if your error handling meets our specification").some
      )

      val question3 = Question.YesNoQuestion(
        Question.Id("3c5cd29d-bec2-463f-8593-cd5412fab1e5"),
        Wording("Does your software meet accessibility standards?"),
        statement = Statement(
          CompoundFragment(
            StatementText("Web-based software must meet level AA of the "),
            StatementLink("Web Content Accessibility Guidelines (WCAG) (opens in new tab)", "https://www.w3.org/WAI/standards-guidelines/wcag/"),
            StatementText(". Desktop software should follow equivalent offline standards.")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Warn,
        errorInfo = ErrorInfo("Select yes if your software meets accessibility standards").some
      )

      val questionnaire = Questionnaire(
        id = Questionnaire.Id("796336a5-f7b4-4dad-8003-a818e342cbb4"),
        label = Questionnaire.Label("Development practices"),
        questions = NonEmptyList.of(
          QuestionItem(question1),
          QuestionItem(question2),
          QuestionItem(question3)
        )
      )
    }

    object ServiceManagementPractices {

      val question1 = Question.YesNoQuestion(
        Question.Id("f67c64be-6a1a-41f4-a899-6c93fa7bd98d"),
        Wording("Do you provide a way for your customers or third parties to tell you about a security risk or incident?"),
        statement = Statement(
          StatementText("We expect you to provide an easy contact method in the case of a security breach.")
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Fail,
        errorInfo = ErrorInfo("Select yes if you provide a way for your customers or third parties to tell you about a security risk or incident").some
      )

      val question2 = Question.YesNoQuestion(
        Question.Id("b30e3d75-b16b-4bcb-b1ae-4f47d8b23fd0"),
        Wording("Do you have a process for notifying HMRC in the case of a security breach?"),
        statement = Statement(
          CompoundFragment(
            StatementText("Any issues concerning the security of personal or customer data must be reported immediately to HMRC by "),
            StatementLink("logging a ticket (opens in new tab)", "https://developer.service.hmrc.gov.uk/devhub-support"),
            StatementText(" within 72 hours, providing a breach contact name and telephone number.")
          ),
          CompoundFragment(
            StatementText("You must also "),
            StatementLink(
              "notify the ICO about personal data breaches (opens in new tab)",
              "https://ico.org.uk/for-organisations/report-a-breach/personal-data-breach/personal-data-breaches-a-guide/"
            ),
            StatementText(" within 72 hours of becoming aware of it.")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Fail,
        errorInfo = ErrorInfo("Select yes if have a process for notifying HMRC in the case of a security breach").some
      )

      val questionnaire = Questionnaire(
        id = Questionnaire.Id("ba30fb9b-db99-4d18-8ed8-8e5d94842bcc"),
        label = Questionnaire.Label("Service management practices"),
        questions = NonEmptyList.of(
          QuestionItem(question1, AskWhen.AskWhenContext(Keys.IN_HOUSE_SOFTWARE, "No")),
          QuestionItem(question2)
        )
      )
    }

    object HandlingPersonalData {

      val question1 = Question.YesNoQuestion(
        Question.Id("31b9f463-eafe-4273-be80-227922048046"),
        Wording("Do you comply with the UK General Data Protection Regulation (UK GDPR)?"),
        statement = Statement(
          StatementText("To be UK GDPR compliant you must keep customer data safe. This includes telling customers:"),
          StatementBullets(
            StatementText("what personal data you will be processing and why"),
            StatementText("that you are responsible for protecting their data"),
            CompoundFragment(
              StatementText("your "),
              StatementLink(
                "lawful basis (opens in new tab)",
                "https://ico.org.uk/for-organisations/uk-gdpr-guidance-and-resources/lawful-basis/a-guide-to-lawful-basis/"
              ),
              StatementText(" for processing personal data")
            )
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Fail,
        errorInfo = ErrorInfo("Select yes if you comply with the UK General Data Protection Regulation").some
      )

      val question2 = Question.YesNoQuestion(
        Question.Id("00ec1641-fc7f-4398-b537-348ddf7ec435"),
        Wording("Do you encrypt all customer data that you handle?"),
        statement = Statement(
          CompoundFragment(
            StatementText("You must encrypt access tokens and personally identifiable data when it is stored and in transit. Read the "),
            StatementLink(
              "UK GDPR guidelines on encryption (opens in new tab)",
              "https://ico.org.uk/for-organisations/uk-gdpr-guidance-and-resources/security/a-guide-to-data-security/encryption/"
            ),
            StatementText(".")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Fail,
        errorInfo = ErrorInfo("Select yes if you encrypt all customer data that you handle").some
      )

      val question3 = Question.ChooseOneOfQuestion(
        Question.Id("36c22dc2-8101-4469-adf4-12717ade4528"),
        Wording("Do you ensure that each customer’s data cannot be accessed by unauthorised users?"),
        statement = Statement(
          CompoundFragment(
            StatementText("Read the National Cyber Security Centre’s guidance on "),
            StatementLink(
              "keeping user data separate (opens in new tab)",
              "https://www.ncsc.gov.uk/collection/cloud-security/implementing-the-cloud-security-principles/separation-between-users"
            ),
            StatementText(" and best practice for "),
            StatementLink("username and password security (opens in new tab)", "https://www.ncsc.gov.uk/collection/passwords/updating-your-approach"),
            StatementText(".")
          )
        ).some,
        marking = ListMap(
          (PossibleAnswer("Yes")                       -> Mark.Pass),
          (PossibleAnswer("No")                        -> Mark.Fail),
          (PossibleAnswer("We only have one customer") -> Mark.Pass)
        ),
        errorInfo = ErrorInfo("Select yes if you ensure that unauthorised users cannot access each customer's data").some
      )

      val question4 = Question.ChooseOneOfQuestion(
        Question.Id("164ff4b1-aa49-484e-82cf-1981835b34cf"),
        Wording("Do you have access control for employees using customer data?"),
        statement = Statement(
          CompoundFragment(
            StatementText("Using a personal security policy and Role Based Access Control (RBAC) will ensure that employees can only access data essential to their job role. Read the "),
            StatementLink(
              "National Cyber Security Centre’s guidance (opens in new tab)",
              "https://www.ncsc.gov.uk/collection/cloud-security/implementing-the-cloud-security-principles/personnel-security"
            ),
            StatementText(".")
          )
        ).some,
        marking = ListMap(
          (PossibleAnswer("Yes")                   -> Mark.Pass),
          (PossibleAnswer("No")                    -> Mark.Fail),
          (PossibleAnswer("We only have one user") -> Mark.Pass)
        ),
        errorInfo = ErrorInfo("Select yes if you have access control for employees using customer data").some
      )

      val question5 = Question.YesNoQuestion(
        Question.Id("10249171-e87a-498e-8239-a417af29e2ff"),
        Wording("Can customers get their data from your software if they switch providers?"),
        statement = Statement(
          CompoundFragment(
            StatementText("You must allow customers to change, export or delete their data if they want to. Read the "),
            StatementLink(
              "UK GDPR guidelines on individuals rights (opens in new tab)",
              "https://ico.org.uk/for-organisations/uk-gdpr-guidance-and-resources/individual-rights/individual-rights/"
            )
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Fail,
        errorInfo = ErrorInfo("Select yes if customers get their data from your software if they switch providers").some
      )

      val question6 = Question.YesNoQuestion(
        Question.Id("a66cd7b1-e8c1-4982-9ee8-727aa172aa9b"),
        Wording("Do you store your customers’ HMRC sign in details?"),
        statement = Statement(
          StatementText("Implementing OAuth 2.0 means there is no need to store HMRC sign in details.")
        ).some,
        yesMarking = Mark.Fail,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo("Select yes if you store your customers’ HMRC sign in details").some
      )

      val questionnaire = Questionnaire(
        id = Questionnaire.Id("19a26563-6d6a-488a-a81b-66436ccd17b7"),
        label = Questionnaire.Label("Handling personal data"),
        questions = NonEmptyList.of(
          QuestionItem(question1),
          QuestionItem(question2),
          QuestionItem(question3),
          QuestionItem(question4),
          QuestionItem(question5, AskWhen.AskWhenContext(Keys.IN_HOUSE_SOFTWARE, "No")),
          QuestionItem(question6, AskWhen.AskWhenContext(Keys.IN_HOUSE_SOFTWARE, "No"))
        )
      )
    }

    object CustomersAuthorisingYourSoftware {

      val question1a = Question.AcknowledgementOnly(
        Question.Id("95da25e8-af3a-4e05-a621-4a5f4ca788f6"),
        Wording("Customers authorising your software"),
        statement = Statement(
          StatementText("Your customers will see the information you provide here when they authorise your software to interact with HMRC."),
          StatementText("Before you continue, you will need:"),
          StatementBullets(
            StatementText("the name of your software"),
            StatementText("the location of your servers which store customer data"),
            StatementText("a link to your privacy policy"),
            StatementText("a link to your terms and conditions")
          )
        ).some
      )

      val question1b = Question.AcknowledgementOnly(
        Question.Id("dba97fee-4a06-4688-846a-89b45dcd7164"),
        Wording("Customers authorising your software"),
        statement = Statement(
          StatementText("Your customers will see the information you provide here when they authorise your software to interact with HMRC."),
          StatementText("Before you continue, you will need:"),
          StatementBullets(
            StatementText("the location of your servers which store customer data"),
            StatementText("a link to your privacy policy"),
            StatementText("a link to your terms and conditions")
          )
        ).some
      )

      val question2 = Question.TextQuestion(
        Question.Id("4d5a41c8-8727-4d09-96c0-e2ce1bc222d3"),
        Wording("Confirm the name of your software"),
        statement = Statement(
          StatementText("We show this name to your users when they authorise your software to interact with HMRC."),
          CompoundFragment(
            StatementText("It must comply with our "),
            StatementLink("naming guidelines (opens in new tab)", "https://developer.service.hmrc.gov.uk/api-documentation/docs/using-the-hub/name-guidelines"),
            StatementText(".")
          )
        ).some,
        label = Question.Label("Application name").some,
        validation = TextValidation.ApplicationName.some,
        errorInfo =
          ErrorInfo("The name of your software must be between 2 and 50 characters and only use ASCII characters excluding <>/\\\"'`", "Enter the name of your software").some
      )

      val question3 = Question.MultiChoiceQuestion(
        Question.Id("57d706ad-c0b8-462b-a4f8-90e7aa58e57a"),
        Wording("Where are your servers that process customer information?"),
        statement = Statement(
          StatementText("For cloud software, check the server location with your cloud provider.")
        ).some,
        afterStatement = Statement(
          CompoundFragment(
            StatementText("Learn about "),
            StatementLink(
              "adequacy agreements (opens in new tab)",
              "https://ico.org.uk/for-organisations/data-protection-and-the-eu/data-protection-and-the-eu-in-detail/adequacy/"
            ),
            StatementText(" or "),
            StatementLink(
              "check if a country has an adequacy agreement (opens in new tab)",
              "https://ico.org.uk/for-organisations/data-protection-and-the-eu/data-protection-and-the-eu-in-detail/the-uk-gdpr/international-data-transfers/"
            ),
            StatementText(" with the UK.")
          )
        ).some,
        marking = ListMap(
          (PossibleAnswer("In the UK")                                   -> Mark.Pass),
          (PossibleAnswer("In the European Economic Area (EEA)")         -> Mark.Pass),
          (PossibleAnswer("Outside the EEA with adequacy agreements")    -> Mark.Pass),
          (PossibleAnswer("Outside the EEA with no adequacy agreements") -> Mark.Pass)
        ),
        hintText = StatementText("Select all that apply.").some,
        errorInfo = ErrorInfo("Select where your servers that process customer information are?").some
      )

      val question4 = Question.ChooseOneOfQuestion(
        Question.Id("b0ae9d71-e6a7-4cf6-abd4-7eb7ba992bc6"),
        Wording("Do you have a privacy policy URL for your software?"),
        statement = None,
        hintText = StatementText("You need a privacy policy covering the software you request production credentials for.").some,
        marking = ListMap(
          (PossibleAnswer("Yes")                                       -> Mark.Pass),
          (PossibleAnswer("No")                                        -> Mark.Fail),
          (PossibleAnswer("The privacy policy is in desktop software") -> Mark.Pass)
        ),
        errorInfo = ErrorInfo("Select yes if you have a privacy policy URL for your software").some
      )

      val question5 = Question.TextQuestion(
        Question.Id("c0e4b068-23c9-4d51-a1fa-2513f50e428f"),
        Wording("What is your privacy policy URL?"),
        statement = None,
        hintText = StatementText("For example https://example.com/privacy-policy").some,
        validation = TextValidation.Url.some
      )

      val question6 = Question.ChooseOneOfQuestion(
        Question.Id("ca6af382-4007-4228-a781-1446231578b9"),
        Wording("Do you have a terms and conditions URL for your software?"),
        statement = None,
        hintText = StatementText("You need terms and conditions covering the software you request production credentials for.").some,
        marking = ListMap(
          (PossibleAnswer("Yes")                                              -> Mark.Pass),
          (PossibleAnswer("No")                                               -> Mark.Fail),
          (PossibleAnswer("The terms and conditions are in desktop software") -> Mark.Pass)
        ),
        errorInfo = ErrorInfo("Select yes if you have a terms and conditions URL for your software").some
      )

      val question7 = Question.TextQuestion(
        Question.Id("0a6d6973-c49a-49c3-93ff-de58daa1b90c"),
        Wording("What is your terms and conditions URL?"),
        statement = None,
        hintText = StatementText("For example https://example.com/terms-conditions").some,
        validation = TextValidation.Url.some
      )

      val questionnaire = Questionnaire(
        id = Questionnaire.Id("3a7f3369-8e28-447c-bd47-efbabeb6d93f"),
        label = Questionnaire.Label("Customers authorising your software"),
        questions = NonEmptyList.of(
          QuestionItem(question1a, AskWhen.AskWhenContext(Keys.NEW_TERMS_OF_USE_UPLIFT, "No")),
          QuestionItem(question1b, AskWhen.AskWhenContext(Keys.NEW_TERMS_OF_USE_UPLIFT, "Yes")),
          QuestionItem(question2, AskWhen.AskWhenContext(Keys.NEW_TERMS_OF_USE_UPLIFT, "No")),
          QuestionItem(question3, AskWhen.AskWhenContext(Keys.IN_HOUSE_SOFTWARE, "No")),
          QuestionItem(question4),
          QuestionItem(question5, AskWhen.AskWhenAnswer(question4, "Yes")),
          QuestionItem(question6),
          QuestionItem(question7, AskWhen.AskWhenAnswer(question6, "Yes"))
        )
      )
    }

    object SoftwareSecurity {

      val question1 = Question.ChooseOneOfQuestion(
        Question.Id("227b404a-ae8a-4a76-9a4b-70bc568109ac"),
        Wording("Do you provide software as a service (SaaS)?"),
        statement = None,
        marking = ListMap(
          (PossibleAnswer("Yes") -> Mark.Pass),
          (PossibleAnswer("No")  -> Mark.Pass)
        ),
        errorInfo = ErrorInfo("Select yes if you provide software as a service").some
      )

      val question2 = Question.YesNoQuestion(
        Question.Id("d6f895de-962c-4dc4-8399-9b995ab5da45"),
        Wording("Has your application passed software penetration testing?"),
        statement = Statement(
          CompoundFragment(
            StatementText("Use either penetration test tools or an independent third party supplier. For penetration testing methodologies read the "),
            StatementLink("National Cyber Security Centre Penetration Guide (opens in new tab)", "https://www.ncsc.gov.uk/guidance/penetration-testing"),
            StatementText(".")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Warn,
        errorInfo = ErrorInfo("Select yes if your application passed software penetration testing").some
      )

      val question3 = Question.YesNoQuestion(
        Question.Id("a26fe624-179c-4beb-b469-63f2dbe358a0"),
        Wording("Do you audit security controls to ensure you comply with data protection law?"),
        statement = Statement(
          CompoundFragment(
            StatementText("Assess your compliance using the "),
            StatementLink(
              "ICO information security checklist (opens in new tab)",
              "https://ico.org.uk/for-organisations/advice-for-small-organisations/checklists/data-protection-self-assessment/information-security-checklist/"
            ),
            StatementText(".")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Warn,
        errorInfo = ErrorInfo("Select yes if you audit security controls to ensure you comply with data protection law").some
      )

      val questionnaire = Questionnaire(
        id = Questionnaire.Id("6c6b18cc-239f-443b-b63d-89393014ea64"),
        label = Questionnaire.Label("Software security"),
        questions = NonEmptyList.of(
          QuestionItem(question1),
          QuestionItem(question2, AskWhen.AskWhenAnswer(question1, "Yes")),
          QuestionItem(question3, AskWhen.AskWhenAnswer(question1, "Yes"))
        )
      )
    }

    object FraudPreventionHeaders {

      val question1 = Question.YesNoQuestion(
        Question.Id("968076cb-6267-43fe-a193-d1b7a090c844"),
        Wording("Does your software submit fraud prevention data?"),
        statement = Statement(
          CompoundFragment(
            StatementText("You must submit header data in line with the "),
            StatementLink("fraud prevention specification (opens in new tab)", "https://developer.service.hmrc.gov.uk/guides/fraud-prevention"),
            StatementText(".")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo("Select yes if your software submits fraud prevention data").some
      )

      val question2 = Question.YesNoQuestion(
        Question.Id("b58f910f-3630-4b0f-9431-7727aed4c2a1"),
        Wording("Have you checked that your software submits fraud prevention data correctly?"),
        statement = Statement(
          CompoundFragment(
            StatementText("Before you submit any header data, you need to use the "),
            StatementLink(
              "Test Fraud Prevention Headers API (opens in new tab)",
              "https://developer.service.hmrc.gov.uk/api-documentation/docs/api/service/txm-fph-validator-api/1.0"
            ),
            StatementText(".")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Fail,
        errorInfo = ErrorInfo("Select yes if you checked that your software submits fraud prevention data correctly").some
      )

      val questionnaire = Questionnaire(
        id = Questionnaire.Id("f6483de4-7bfa-49d2-b4a2-70f95316472e"),
        label = Questionnaire.Label("Fraud prevention data"),
        questions = NonEmptyList.of(
          QuestionItem(question1, AskWhen.AskWhenContext(Keys.VAT_OR_ITSA, "Yes")),
          QuestionItem(question2, AskWhen.AskWhenContext(Keys.VAT_OR_ITSA, "Yes"))
        )
      )
    }

    object MarketingYourSoftware {

      val question1 = Question.YesNoQuestion(
        Question.Id("169f2ba5-4a07-438a-8eaa-cfc0efd5cdcf"),
        Wording("Do you use HMRC logos in your software, marketing or website?"),
        statement = None,
        yesMarking = Mark.Warn,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo("Select yes if you use HMRC logos in your software, marketing or website").some
      )

      val question2 = Question.ChooseOneOfQuestion(
        Question.Id("3a37889c-6e6c-4aa8-a818-12ac28f7dcc2"),
        Wording("Do adverts in your software comply with UK standards?"),
        statement = Statement(
          StatementText("Advertising that appears in your software (including third party advertising) must follow:"),
          StatementBullets(
            StatementLink("Advertising Standards Authority Codes (opens in new tab)", "https://www.asa.org.uk/codes-and-rulings/advertising-codes.html "),
            StatementLink("UK marketing and advertising laws (opens in new tab)", "https://www.gov.uk/marketing-advertising-law/regulations-that-affect-advertising ")
          )
        ).some,
        marking = ListMap(
          (PossibleAnswer("Yes")                                 -> Mark.Pass),
          (PossibleAnswer("No")                                  -> Mark.Warn),
          (PossibleAnswer("There are no adverts in my software") -> Mark.Pass)
        ),
        errorInfo = ErrorInfo("Select yes if adverts in your software comply with UK standards").some
      )

      val question3 = Question.ChooseOneOfQuestion(
        Question.Id("0b4695a0-f9bd-4595-9383-279f64ff3e2e"),
        Wording("Do you advertise your software as ‘HMRC recognised’?"),
        statement = Statement(
          StatementText("Only use ‘HMRC recognised’ when advertising your software.  Do not use terms like ‘accredited’ or ‘approved’.")
        ).some,
        marking = ListMap(
          PossibleAnswer("Yes")                            -> Mark.Pass,
          PossibleAnswer("No, I call it something else")   -> Mark.Warn,
          PossibleAnswer("I do not advertise my software") -> Mark.Pass
        ),
        errorInfo = ErrorInfo("Select yes if you advertise your software as ‘HMRC recognised’").some
      )

      val question4 = Question.ChooseOneOfQuestion(
        Question.Id("1dd933ee-7f89-4eb4-a54e-bc54396afa55"),
        Wording("Do you get customers’ consent before sharing their personal data for marketing?"),
        statement = Statement(
          CompoundFragment(
            StatementText("You must not share customers’ personal data without their consent. Read the "),
            StatementLink(
              "Direct Marketing Guidance (opens in new tab)",
              "https://ico.org.uk/for-organisations/direct-marketing-and-privacy-and-electronic-communications/direct-marketing-guidance/"
            ),
            StatementText(" from the Information Commissioner’s Office.")
          )
        ).some,
        marking = ListMap(
          (PossibleAnswer("Yes")                          -> Mark.Pass),
          (PossibleAnswer("No")                           -> Mark.Fail),
          (PossibleAnswer("I do not share customer data") -> Mark.Pass)
        ),
        errorInfo = ErrorInfo("Select yes if you get your customers’ consent before sharing their personal data for marketing").some
      )

      val questionnaire = Questionnaire(
        id = Questionnaire.Id("79590bd3-cc0d-49d9-a14d-6fa5dfc73f39"),
        label = Questionnaire.Label("Marketing your software"),
        questions = NonEmptyList.of(
          QuestionItem(question1),
          QuestionItem(question2, AskWhen.AskWhenContext(Keys.IN_HOUSE_SOFTWARE, "No")),
          QuestionItem(question3, AskWhen.AskWhenContext(Keys.IN_HOUSE_SOFTWARE, "No")),
          QuestionItem(question4, AskWhen.AskWhenContext(Keys.IN_HOUSE_SOFTWARE, "No"))
        )
      )
    }

    object ItsaGeneral {

      val question1 = Question.YesNoQuestion(
        Question.Id("68af9855-98b3-4209-ac0d-024d2e0f0299"),
        Wording("Have you read the Process for being granted Production access?"),
        statement = Statement(
          CompoundFragment(
            StatementText("Have you read the "),
            StatementLink(
              "Process for being granted Production access (opens in new tab)",
              "https://developer.service.hmrc.gov.uk/guides/income-tax-mtd-end-to-end-service-guide/documentation/how-to-integrate.html#process-for-being-granted-production-access"
            ),
            StatementText(" in the "),
            StatementLink(
              "Making Tax Digital Income Tax end-to-end service guide (opens in new tab)",
              "https://developer.service.hmrc.gov.uk/guides/income-tax-mtd-end-to-end-service-guide/"
            ),
            StatementText("?")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo("Select Yes to confirm that you have read the document or No if you have not").some
      )

      val question2 = Question.YesNoQuestion(
        Question.Id("217161e7-80c3-4a46-bcb3-c3aeab675ab6"),
        Wording("Have you tested all APIs and endpoints as described in the Testing requirements?"),
        statement = Statement(
          CompoundFragment(
            StatementText("Have you tested all APIs and endpoints as described in the "),
            StatementLink(
              "Testing requirements (opens in new tab)",
              "https://developer.service.hmrc.gov.uk/guides/income-tax-mtd-end-to-end-service-guide/documentation/how-to-integrate.html#testing-requirements"
            ),
            StatementText("?")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo("Select Yes to confirm that you have tested all APIs and endpoints or No if you have not").some
      )

      // Note that question 3 is a duplicate question about fraud headers and has been left out deliberately

      val question4 = Question.YesNoQuestion(
        Question.Id("eb343a3b-13fe-4e6b-bc23-6624d27491cc"),
        Wording("Have all API calls been made through your software during testing, rather than through a submission tool?"),
        statement = None,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo("Select Yes to confirm that all API calls have been made through your software during testing or No if not").some
      )

      val question5 = Question.YesNoQuestion(
        Question.Id("14946732-0850-432d-be4d-f13f4f46bebe"),
        Wording("Can customers access and export all records created in the software?"),
        statement = None,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo("Select Yes to confirm that customers can access and export all records created in the software or No if not").some
      )

      val question6 = Question.ChooseOneOfQuestion(
        Question.Id("5c428263-bc45-4839-9cbb-95d0160d6a1d"),
        Wording("Who is your software designed for?"),
        statement = None,
        marking = ListMap(
          (PossibleAnswer("Agents")      -> Mark.Pass),
          (PossibleAnswer("Individuals") -> Mark.Pass)
        ),
        errorInfo = ErrorInfo("Select who your software is designed for").some
      )

      val question7 = Question.ChooseOneOfQuestion(
        Question.Id("a5e0b14e-d264-4a5d-a412-ce0a880e0f7d"),
        Wording("Which type of product does your software support?"),
        statement = None,
        marking = ListMap(
          (PossibleAnswer("In-Year product only")     -> Mark.Pass),
          (PossibleAnswer("End of Year product only") -> Mark.Pass),
          (PossibleAnswer("Full End to End product")  -> Mark.Pass)
        ),
        errorInfo = ErrorInfo("Select the type of product that your software supports").some
      )

      val question8 = Question.YesNoQuestion(
        Question.Id("9748f2b0-93b3-4a15-92dd-6fe4d6bc217a"),
        Wording("Are you building your software iteratively?"),
        statement = None,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo("Select Yes to confirm that you are building your software iteratively or No if not").some
      )

      val question9 = Question.ChooseOneOfQuestion(
        Question.Id("8dca895a-b82e-449b-8cbe-d0dedfd8921a"),
        Wording("If you are building your software iteratively, which stage of the build are you requesting production access for?"),
        statement = None,
        marking = ListMap(
          (PossibleAnswer("In-Year product only")     -> Mark.Pass),
          (PossibleAnswer("End of Year product only") -> Mark.Pass),
          (PossibleAnswer("Full End to End product")  -> Mark.Pass)
        ),
        errorInfo = ErrorInfo("Select the stage of the build are you requesting production access for").some
      )

      val question10 = Question.YesNoQuestion(
        Question.Id("31d92952-4a4d-418e-a33e-954ffd5efaf2"),
        Wording("Do you have customers submitting returns for the 2024 to 2025 testing year?"),
        statement = None,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo("Select Yes to confirm that you have customers submitting returns for the 2024 to 2025 testing year or No if not").some
      )

      val question11 = Question.MultiChoiceQuestion(
        Question.Id("540b516f-1b22-44df-a529-4546ad9d564e"),
        Wording("Which business income types does your software support?"),
        statement = None,
        marking = ListMap(
          (PossibleAnswer("Self-Employment")  -> Mark.Pass),
          (PossibleAnswer("UK Property")      -> Mark.Pass),
          (PossibleAnswer("Foreign Property") -> Mark.Pass)
        ),
        hintText = StatementText("Select all that apply.").some,
        errorInfo = ErrorInfo("Select the business income types that your software supports").some
      )

      val question12 = Question.MultiChoiceQuestion(
        Question.Id("b27d4fa7-4903-4751-a8dd-2cf281ae5d38"),
        Wording("Which quarterly period types does your software support?"),
        statement = None,
        marking = ListMap(
          (PossibleAnswer("Standard quarterly") -> Mark.Pass),
          (PossibleAnswer("Calendar quarterly") -> Mark.Pass)
        ),
        hintText = StatementText("Select all that apply.").some,
        errorInfo = ErrorInfo("Select the quarterly period types that your software supports").some
      )

      val question13 = Question.YesNoQuestion(
        Question.Id("e6335a3c-66da-4587-b405-90ed7a573154"),
        Wording("Do you clearly tell customers when non-mandated income sources are not supported and link them to the list of compatible software?"),
        statement = Statement(
          CompoundFragment(
            StatementText("Do you clearly tell customers when non-mandated income sources are not supported and link them to the list of "),
            StatementLink(
              "compatible software (opens in new tab)",
              "https://www.gov.uk/guidance/choose-the-right-software-for-making-tax-digital-for-income-tax"
            ),
            StatementText("?")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo(
          "Select Yes to confirm that you clearly tell customers when non-mandated income sources are not supported and link them to the list of compatible software or No if you do not"
        ).some
      )

      val question14 = Question.MultiChoiceQuestion(
        Question.Id("fd2cf61a-08de-4517-975c-729bf7ea5681"),
        Wording("Which accounting methods does your software support?"),
        statement = None,
        marking = ListMap(
          (PossibleAnswer("Cash")     -> Mark.Pass),
          (PossibleAnswer("Accruals") -> Mark.Pass)
        ),
        hintText = StatementText("Select all that apply.").some,
        errorInfo = ErrorInfo("Select the accounting methods that your software supports").some
      )

      // Note question 15 been left out because it's a duplicate with question 13

      val question16 = Question.YesNoQuestion(
        Question.Id("51dd35e9-2445-4041-8e8e-1122cf367aff"),
        Wording("If your software does not support end of year functionality, including final declaration, do you clearly tell customers where to find compatible software?"),
        statement = Statement(
          CompoundFragment(
            StatementText("If your software does not support end of year functionality, including final declaration, do you clearly tell customers where to find "),
            StatementLink(
              "compatible software (opens in new tab)",
              "https://www.gov.uk/guidance/choose-the-right-software-for-making-tax-digital-for-income-tax"
            ),
            StatementText("?")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo(
          "Select Yes to confirm that you clearly tell customers if your software does not support end of year functionality, including final declaration, and link them to the list of compatible software or No if you do not"
        ).some
      )

      val question17 = Question.YesNoQuestion(
        Question.Id("902e1624-2640-4fdf-88df-89eaeeb4bc5f"),
        Wording("Does your software allow customers to request and view a tax calculation using the Individual Calculations (MTD) API?"),
        statement = Statement(
          CompoundFragment(
            StatementText("Does your software allow customers to request and view a tax calculation using the "),
            StatementLink(
              "Individual Calculations (MTD) API (opens in new tab)",
              "https://developer.service.hmrc.gov.uk/api-documentation/docs/api/service/individual-calculations-api"
            ),
            StatementText("?")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo =
          ErrorInfo("Select Yes to confirm that your software allows customers to request and view a tax calculation using the Individual Calculations (MTD) API or No if not").some
      )

      val question18 = Question.YesNoQuestion(
        Question.Id("38ff589a-d06f-4220-8d48-ea5821092063"),
        Wording("If customers can view a tax calculation, does it include a disclaimer about its accuracy?"),
        statement = None,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo("Select Yes to confirm that if customers can view a tax calculation it includes a disclaimer about its accuracy or No if not").some
      )

      val question19 = Question.YesNoQuestion(
        Question.Id("389872f8-f322-426d-a25f-7c77406ef25e"),
        Wording("If customers cannot view a tax calculation, do you direct them to their HMRC personal tax or business tax account to view the calculation?"),
        statement = None,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo(
          "Select Yes to confirm that if customers cannot view a tax calculation you direct them to their HMRC personal tax or business tax account to view the calculation or No if not"
        ).some
      )

      val question20 = Question.YesNoQuestion(
        Question.Id("b3fd766a-7c00-4109-af00-6a96683b2fe9"),
        Wording("Does your software return and display appropriate error messages for all API calls?"),
        statement = None,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo("Select Yes to confirm that your software returns and displays appropriate error messages for all API calls or No if not").some
      )

      val questionnaire = Questionnaire(
        id = Questionnaire.Id("d43642d2-b741-458a-8008-bbd442b8b844"),
        label = Questionnaire.Label("ITSA General"),
        questions = NonEmptyList.of(
          QuestionItem(question1, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question2, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question4, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question5, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question6, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question7, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question8, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question9, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question10, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question11, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question12, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question13, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question14, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question16, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question17, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question18, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question19, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes")),
          QuestionItem(question20, AskWhen.AskWhenContext(Keys.ITSA_GENERAL, "Yes"))
        )
      )
    }

    object ItsaInYear {

      val question1 = Question.YesNoQuestion(
        Question.Id("17fe8a8e-6062-4f46-9138-c5bdd53e022e"),
        Wording("Can your software retrieve business details using the Business Details (MTD) API?"),
        statement = Statement(
          CompoundFragment(
            StatementText("Can your software retrieve business details using the "),
            StatementLink(
              "Business Details (MTD) API (opens in new tab)",
              "https://developer.service.hmrc.gov.uk/api-documentation/docs/api/service/business-details-api"
            ),
            StatementText("?")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo("Select Yes to confirm that your software can retrieve business details using the Business Details (MTD) API or No if not").some
      )

      val question2 = Question.YesNoQuestion(
        Question.Id("ef721e7b-7c98-4f71-8dc7-f7449195cd6c"),
        Wording("If your software supports quarterly submissions, can users create and amend a business's quarterly period type?"),
        statement = None,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo =
          ErrorInfo("Select Yes to confirm that if your software supports quarterly submissions, users can create and amend a business's quarterly period type or No if not").some
      )

      val questionnaire = Questionnaire(
        id = Questionnaire.Id("917253e2-ec08-4118-a35a-1424abe0570c"),
        label = Questionnaire.Label("ITSA In year"),
        questions = NonEmptyList.of(
          QuestionItem(question1, AskWhen.AskWhenContext(Keys.ITSA_IN_YEAR, "Yes")),
          QuestionItem(question2, AskWhen.AskWhenContext(Keys.ITSA_IN_YEAR, "Yes"))
        )
      )
    }

    object ItsaEndOfYear {

      // Note - missed out question 1, not sure of wording.

      val question2 = Question.YesNoQuestion(
        Question.Id("0a1be1b5-ca5f-4747-a9c8-2999bb1bbf7f"),
        Wording("If your software supports both cash and accruals, can customers retrieve and update their accounting type before final declaration using the Business Details (MTD) API?"),
        statement = Statement(
          CompoundFragment(
            StatementText("If your software supports both cash and accruals, can customers retrieve and update their accounting type before final declaration using the "),
            StatementLink(
              "Business Details (MTD) API (opens in new tab)",
              "https://developer.service.hmrc.gov.uk/api-documentation/docs/api/service/business-details-api"
            ),
            StatementText("?")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo(
          "Select Yes to confirm that customers can retrieve and update their accounting type before final declaration using the Business Details (MTD) API if your software supports both cash and accruals or No if not"
        ).some
      )

      val question3 = Question.YesNoQuestion(
        Question.Id("f81df0b1-2934-4f03-8abb-577ae961c54a"),
        Wording("Does your software retrieve final declaration obligations using the Obligations (MTD) API?"),
        statement = Statement(
          CompoundFragment(
            StatementText("Does your software retrieve final declaration obligations using the "),
            StatementLink(
              "Obligations (MTD) API (opens in new tab)",
              "https://developer.service.hmrc.gov.uk/api-documentation/docs/api/service/obligations-api"
            ),
            StatementText("?")
          )
        ).some,
        yesMarking = Mark.Pass,
        noMarking = Mark.Pass,
        errorInfo = ErrorInfo("Select Yes to confirm that your software retrieves final declaration obligations using the Obligations (MTD) API or No if not").some
      )

      val questionnaire = Questionnaire(
        id = Questionnaire.Id("49c38c51-9662-48f7-8bfc-ced1cc09addf"),
        label = Questionnaire.Label("ITSA End of year"),
        questions = NonEmptyList.of(
          QuestionItem(question2, AskWhen.AskWhenContext(Keys.ITSA_END_OF_YEAR, "Yes")),
          QuestionItem(question3, AskWhen.AskWhenContext(Keys.ITSA_END_OF_YEAR, "Yes"))
        )
      )
    }

    val allIndividualQuestionnaires = List(
      OrganisationDetails.questionnaire,
      DevelopmentPractices.questionnaire,
      ServiceManagementPractices.questionnaire,
      HandlingPersonalData.questionnaire,
      CustomersAuthorisingYourSoftware.questionnaire,
      SoftwareSecurity.questionnaire,
      FraudPreventionHeaders.questionnaire,
      MarketingYourSoftware.questionnaire,
      ItsaGeneral.questionnaire,
      ItsaInYear.questionnaire,
      ItsaEndOfYear.questionnaire
    )

    val activeQuestionnaireGroupings =
      NonEmptyList.of(
        GroupOfQuestionnaires(
          heading = "About your organisation",
          links = NonEmptyList.of(
            OrganisationDetails.questionnaire,
            MarketingYourSoftware.questionnaire
          )
        ),
        GroupOfQuestionnaires(
          heading = "About your processes",
          links = NonEmptyList.of(
            DevelopmentPractices.questionnaire,
            ServiceManagementPractices.questionnaire
          )
        ),
        GroupOfQuestionnaires(
          heading = "About your software",
          links = NonEmptyList.of(
            HandlingPersonalData.questionnaire,
            SoftwareSecurity.questionnaire,
            FraudPreventionHeaders.questionnaire,
            CustomersAuthorisingYourSoftware.questionnaire
          )
        ),
        GroupOfQuestionnaires(
          heading = "Income Tax Self Assessment (ITSA)",
          links = NonEmptyList.of(
            ItsaGeneral.questionnaire,
            ItsaInYear.questionnaire,
            ItsaEndOfYear.questionnaire
          )
        )
      )

  }
}
