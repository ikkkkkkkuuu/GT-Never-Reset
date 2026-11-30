package com.xyp.gtneverreset.common.wireless;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;

public interface WirelessControllerVersion {

    long wirelessFrequency$version();

    void gtnr$recordOpticalHatch(IGregTechTileEntity hatch);
}
