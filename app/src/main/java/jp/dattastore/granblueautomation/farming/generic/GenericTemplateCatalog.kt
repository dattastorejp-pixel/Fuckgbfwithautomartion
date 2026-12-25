package jp.dattastore.granblueautomation.farming.generic

import jp.dattastore.granblueautomation.vision.TemplateCatalog

object GenericTemplateIds {
    const val ATTACK_BUTTON = "generic.attack"
    const val COOP_START_BUTTON = "generic.coop_start"
    const val PLAY_AGAIN_BUTTON = "generic.play_again"
}

fun TemplateCatalog.toGenericControlTemplates(): Map<GenericControl, GenericControlTemplate> {
    val result = linkedMapOf<GenericControl, GenericControlTemplate>()
    get(GenericTemplateIds.ATTACK_BUTTON)?.let { template ->
        result[GenericControl.ATTACK_BUTTON] = GenericControlTemplate(
            bitmap = template.bitmap,
            region = template.region,
            minConfidence = template.minConfidence,
        )
    }
    get(GenericTemplateIds.COOP_START_BUTTON)?.let { template ->
        result[GenericControl.COOP_START_BUTTON] = GenericControlTemplate(
            bitmap = template.bitmap,
            region = template.region,
            minConfidence = template.minConfidence,
        )
    }
    get(GenericTemplateIds.PLAY_AGAIN_BUTTON)?.let { template ->
        result[GenericControl.PLAY_AGAIN_BUTTON] = GenericControlTemplate(
            bitmap = template.bitmap,
            region = template.region,
            minConfidence = template.minConfidence,
        )
    }
    return result
}
