package fi.dy.masa.litematica.compat.iris;

import com.google.common.annotations.VisibleForTesting;

import fi.dy.masa.malilib.MaLiLibFabricData;
import fi.dy.masa.malilib.compat.ModIds;
import fi.dy.masa.litematica.Litematica;

@VisibleForTesting
@Deprecated
public class IrisCompat
{
//	private static boolean isIrisLoaded = false;
//	private static String irisVersion = "";
	private static boolean wasWarned = false;
//	private static boolean pipelinesRegistered = false;

//	public static void register()
//	{
//		if (MaLiLibFabricData.ALL_MOD_VERSIONS.containsKey(ModIds.iris))
//		{
//			irisVersion = MaLiLibFabricData.ALL_MOD_VERSIONS.get(ModIds.iris);
//			isIrisLoaded = true;
//		}
//
//		display();
//	}
//
//	private static void registerIfPossible()
//	{
//		if (!isIrisLoaded && MaLiLibFabricData.ALL_MOD_VERSIONS.containsKey(ModIds.iris))
//		{
//			irisVersion = MaLiLibFabricData.ALL_MOD_VERSIONS.get(ModIds.iris);
//			isIrisLoaded = true;
//			display();
//		}
//	}
//
//	private static void display()
//	{
//		Litematica.LOGGER.info("Iris: [{}]", isIrisLoaded ? irisVersion : "N/F");
//	}
//
//	public static boolean hasIris()
//	{
//		registerIfPossible();
//		return isIrisLoaded;
//	}
//
//	public static String getIrisVersion()
//	{
//		registerIfPossible();
//		return irisVersion;
//	}
//
//	public static boolean isShaderActive()
//	{
//		if (hasIris())
//		{
//			return IrisApi.getInstance().isShaderPackInUse();
//		}
//
//		return false;
//	}

	public static void tickHasBeenWarned()
	{
		wasWarned = true;
	}

	public static boolean hasBeenWarned()
	{
		return wasWarned;
	}

//	public static boolean isShadowPassActive()
//	{
//		if (hasIris())
//		{
//			return IrisApi.getInstance().isRenderingShadowPass();
//		}
//
//		return false;
//	}
//
//	public static void registerPipelines()
//	{
//		if (hasIris() && !pipelinesRegistered)
//		{
//			Litematica.LOGGER.info("Assigning Litematica Pipelines to Iris Programs:");
//
//			// LEGACY_TERRAIN
//			IrisApi.getInstance().assignPipeline(LitematicaPipelines.LEGACY_SOLID_TERRAIN, IrisProgram.TERRAIN_SOLID);
//			IrisApi.getInstance().assignPipeline(LitematicaPipelines.LEGACY_WIREFRAME, IrisProgram.LINES);
//			IrisApi.getInstance().assignPipeline(LitematicaPipelines.LEGACY_CUTOUT_TERRAIN, IrisProgram.TERRAIN_CUTOUT);
//
//			// LEGACY_TERRAIN_OFFSET
//			IrisApi.getInstance().assignPipeline(LitematicaPipelines.LEGACY_SOLID_TERRAIN_OFFSET, IrisProgram.TERRAIN_SOLID);
//			IrisApi.getInstance().assignPipeline(LitematicaPipelines.LEGACY_WIREFRAME_OFFSET, IrisProgram.LINES);
//			IrisApi.getInstance().assignPipeline(LitematicaPipelines.LEGACY_CUTOUT_TERRAIN_OFFSET, IrisProgram.TERRAIN_CUTOUT);
//
//			// LEGACY_TERRAIN_TRANSLUCENT
//			IrisApi.getInstance().assignPipeline(LitematicaPipelines.LEGACY_TRANSLUCENT, IrisProgram.TRANSLUCENT);
//			IrisApi.getInstance().assignPipeline(LitematicaPipelines.LEGACY_TRANSLUCENT_OFFSET, IrisProgram.TRANSLUCENT);
//
//			pipelinesRegistered = true;
//		}
//	}
}
