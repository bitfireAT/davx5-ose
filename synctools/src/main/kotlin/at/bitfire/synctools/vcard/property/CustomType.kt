/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.vcard.property

import ezvcard.parameter.EmailType
import ezvcard.parameter.RelatedType
import ezvcard.parameter.TelephoneType
import ezvcard.parameter.UrlType

/**
 * Custom TYPE parameter definitions
 */
object CustomType {

    object Email {
        val MOBILE: EmailType = EmailType.get("x-mobile")
    }

    object Nickname {
        const val INITIALS = "x-initials"
        const val MAIDEN_NAME = "x-maiden-name"
        const val SHORT_NAME = "x-short-name"
    }

    object Phone {
        val ASSISTANT: TelephoneType = TelephoneType.get("x-assistant")
        val CALLBACK: TelephoneType = TelephoneType.get("x-callback")
        val COMPANY_MAIN: TelephoneType = TelephoneType.get("x-company_main")
        val MMS: TelephoneType = TelephoneType.get("x-mms")
        val RADIO: TelephoneType = TelephoneType.get("x-radio")
        val TELEX: TelephoneType = TelephoneType.get("x-telex")
    }

    object Related {
        val ASSISTANT: RelatedType = RelatedType.get("assistant")
        val BROTHER: RelatedType = RelatedType.get("brother")
        val DOMESTIC_PARTNER: RelatedType = RelatedType.get("domestic-partner")
        val FATHER: RelatedType = RelatedType.get("father")
        val MANAGER: RelatedType = RelatedType.get("manager")
        val MOTHER: RelatedType = RelatedType.get("mother")
        val PARTNER: RelatedType = RelatedType.get("partner")
        val REFERRED_BY: RelatedType = RelatedType.get("referred-by")
        val SISTER: RelatedType = RelatedType.get("sister")

        val OTHER: RelatedType = RelatedType.get("other")
    }

    object Url {
        val TYPE_HOMEPAGE: UrlType = UrlType.get("x-homepage")
        val TYPE_BLOG: UrlType = UrlType.get("x-blog")
        val TYPE_PROFILE: UrlType = UrlType.get("x-profile")
        val TYPE_FTP: UrlType = UrlType.get("x-ftp")
    }

}