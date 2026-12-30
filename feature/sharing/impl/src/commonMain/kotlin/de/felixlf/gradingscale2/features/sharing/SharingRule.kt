package de.felixlf.gradingscale2.features.sharing

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined._18UpRating
import androidx.compose.ui.graphics.vector.ImageVector
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rules_adult
import de.felixlf.gradingscale2.core.ui.resources.rules_linked
import de.felixlf.gradingscale2.core.ui.resources.rules_no_abuse
import de.felixlf.gradingscale2.core.ui.resources.rules_no_people
import de.felixlf.gradingscale2.core.ui.resources.rules_own_work
import de.felixlf.gradingscale2.core.ui.resources.rules_public
import de.felixlf.gradingscale2.core.ui.resources.rules_removal
import org.jetbrains.compose.resources.StringResource

/**
 * The sharing rules in the order of the published text, without the contact address, which closes it. Once sharing is
 * released, a changed text raises [de.felixlf.gradingscale2.entities.sharing.SharingRules.VERSION].
 */
internal enum class SharingRule(val icon: ImageVector, val text: StringResource) {
    Public(Icons.Outlined.Public, Res.string.rules_public),
    Linked(Icons.Outlined.Person, Res.string.rules_linked),
    Adult(Icons.Outlined._18UpRating, Res.string.rules_adult),
    OwnWork(Icons.Outlined.Edit, Res.string.rules_own_work),
    NoPeople(Icons.Outlined.PersonOff, Res.string.rules_no_people),
    NoAbuse(Icons.Outlined.Block, Res.string.rules_no_abuse),
    Removal(Icons.Outlined.Flag, Res.string.rules_removal),
}
