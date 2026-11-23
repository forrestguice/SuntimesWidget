/**
    Copyright (C) 2026 Forrest Guice
    This file is part of SuntimesWidget.

    SuntimesWidget is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    SuntimesWidget is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with SuntimesWidget.  If not, see <http://www.gnu.org/licenses/>.
*/

package com.forrestguice.suntimeswidget.getfix;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.util.AttributeSet;
import android.util.Log;
import android.view.ActionMode;
import android.view.Menu;
import android.view.MenuItem;
import android.view.textclassifier.TextClassifier;

import com.forrestguice.annotation.Nullable;
import com.forrestguice.suntimeswidget.R;
import com.forrestguice.suntimeswidget.calculator.core.Location;
import com.forrestguice.suntimeswidget.views.Toast;
import com.forrestguice.support.widget.AppCompatEditText;
import com.google.openlocationcode.OpenLocationCode;

import java.text.DecimalFormat;
import java.util.Locale;

public class EditTextCoordinates extends AppCompatEditText
{
    public EditTextCoordinates(Context context) {
        super(context);
        init(context);
    }

    public EditTextCoordinates(Context context, AttributeSet attrs)
    {
        super(context, attrs);
        init(context);
    }

    protected void init(Context context)
    {
        if (Build.VERSION.SDK_INT >= 26) {
            setTextClassifier(TextClassifier.NO_OP);    // turn off classification; prevents the "call" item (and other special items) from appearing in the context menu
        }
        if (Build.VERSION.SDK_INT >= 23) {
            setCustomInsertionActionModeCallback(insertionMenu);
        }
        setCustomSelectionActionModeCallback(selectionMenu);
    }

    private final ActionMode.Callback insertionMenu = new EditTextCoordinatesMenu();
    private final ActionMode.Callback selectionMenu = new EditTextCoordinatesSelectionMenu();

    protected class EditTextCoordinatesSelectionMenu extends EditTextCoordinatesMenu
    {
        @Override
        public boolean onCreateActionMode(ActionMode mode, Menu menu) {
            super.onCreateActionMode(mode, menu);
            mode.getMenuInflater().inflate(R.menu.placesedit_copy, menu);
            return true;
        }
    }

    protected class EditTextCoordinatesMenu implements ActionMode.Callback
    {
        @Override
        public boolean onCreateActionMode(ActionMode mode, Menu menu) {
            mode.getMenuInflater().inflate(R.menu.placesedit_paste, menu);
            return true;
        }

        @Override
        public boolean onPrepareActionMode(ActionMode mode, Menu menu)
        {
            Coordinates.CoordinateType type = Coordinates.CoordinateType.NONE;
            String pastedText = getClipboardText();
            if (pastedText != null) {
                type = Coordinates.parseCoordinates(getContext(), pastedText).type;
            }

            MenuItem pasteItem = menu.findItem(android.R.id.paste);
            MenuItem pasteItem_coordinates = menu.findItem(R.id.action_paste_coordinates);
            MenuItem pasteItem_pluscode = menu.findItem(R.id.action_paste_pluscode);

            pasteItem_coordinates.setVisible(false);
            pasteItem_coordinates.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);

            pasteItem_pluscode.setVisible(false);
            pasteItem_pluscode.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);

            switch (type)
            {
                case GEO_URI:
                case COORDINATE_LIST:
                    pasteItem_coordinates.setVisible(true);
                    pasteItem.setVisible(false);
                    break;

                case FULL_PLUS_CODE:
                    pasteItem_pluscode.setVisible(true);
                    pasteItem.setVisible(false);
                    break;
            }
            return true;
        }

        @Override
        public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
            return onTextContextMenuItem(item.getItemId());
        }

        @Override
        public void onDestroyActionMode(ActionMode mode) {}
    }

    @Override
    public boolean onTextContextMenuItem(int id)
    {
        if (id == android.R.id.paste || id == R.id.action_paste_coordinates || id == R.id.action_paste_pluscode)
        {
            String pastedText = getClipboardText();
            if (pastedText != null && listener != null)
            {
                Coordinates c = Coordinates.parseCoordinates(getContext(), pastedText);
                double[] coordinates = c.values;
                if (coordinates != null && coordinates.length == 3) {
                    if (listener.onPasted(coordinates[0], coordinates[1], coordinates[2])) {    // onPasted( latitude, longitude, altitude )
                        showToast(getContext(), c);
                        return true;
                    }

                } else if (coordinates != null && coordinates.length == 2) {
                    if (listener.onPasted(coordinates[0], coordinates[1])) {                    // onPasted( latitude, longitude )
                        showToast(getContext(), c);
                        return true;
                    }
                }
            }

        } else if (id == R.id.action_copy_coordinates) {
            if (listener != null) {
                listener.onRequestCopy(getContext(), Coordinates.CoordinateType.GEO_URI);
            }

        } else if (id == R.id.action_copy_pluscode) {
            if (listener != null) {
                listener.onRequestCopy(getContext(), Coordinates.CoordinateType.FULL_PLUS_CODE);
            }
        }
        return super.onTextContextMenuItem(id);
    }

    public void showToast(Context context, Coordinates c)
    {
        if (c.text != null && c.values != null)
        {
            String message = null;
            switch (c.type) {

                case GEO_URI:
                case COORDINATE_LIST:
                    message = context.getString(R.string.location_format_latlon, formatCoordinate(c.values[0]), formatCoordinate(c.values[1]));
                    break;

                case FULL_PLUS_CODE:
                    message = c.text + "\n" + context.getString(R.string.location_format_latlon, formatCoordinate(c.values[0]), formatCoordinate(c.values[1]));
                    break;
            }

            if (message != null) {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Nullable
    protected String getClipboardText()
    {
        ClipboardManager clipboard = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null)
        {
            ClipData clip = clipboard.getPrimaryClip();
            if (clip != null) {
                return clip.getItemAt(0).getText().toString();
            }
        }
        return null;
    }

    /**
     * Coordinates
     */
    public static class Coordinates
    {
        public enum CoordinateType {
            NONE, GEO_URI, COORDINATE_LIST, FULL_PLUS_CODE
        }

        public CoordinateType type;
        public double[] values;
        public String text;

        public Coordinates(String text, double[] values, CoordinateType type)
        {
            this.text = text;
            this.values = values;
            this.type = (values != null && values.length >= 2) ? type : CoordinateType.NONE;
        }

        public static Coordinates parseCoordinates(Context context, String text)
        {
            if (text.contains("+")) {           // olc "plus code"
                return new Coordinates(text, parseOpenLocationCode(context, text), CoordinateType.FULL_PLUS_CODE);

            } else if (text.contains(",")) {    // "geo:" uri (or "," delimited list)
                return new Coordinates(text, parseGeoUri(text), CoordinateType.GEO_URI);

            } else if (text.contains(";")) {    // ";" delimited list
                return new Coordinates(text, parseCoordinates(text, ";"), CoordinateType.COORDINATE_LIST);

            } else if (text.contains("|")) {    // "|" delimited list
                return new Coordinates(text, parseCoordinates(text, "|"), CoordinateType.COORDINATE_LIST);
            }
            return new Coordinates(null, null, CoordinateType.NONE);
        }

        /**
         * @return array with 2 or 3 elements, or null if unable to parse coordinates
         */
        @Nullable
        protected static double[] parseCoordinates(String text, String delimiter)
        {
            if (text.contains(delimiter))
            {
                try {
                    String[] parts = text.split(delimiter);
                    switch (parts.length)
                    {
                        case 4:
                            String label = parts[0];    // ignore label
                            return new double[] {
                                    Double.parseDouble(parts[1]),
                                    Double.parseDouble(parts[2]),
                                    Double.parseDouble(parts[3]) };
                        case 3:
                            return new double[] {
                                    Double.parseDouble(parts[0]),
                                    Double.parseDouble(parts[1]),
                                    Double.parseDouble(parts[2]) };
                        case 2:
                            return new double[] {
                                    Double.parseDouble(parts[0]),
                                    Double.parseDouble(parts[1]) };
                        default:
                            return null;
                    }

                } catch (NumberFormatException e) {
                    return null;
                }
            }
            return null;
        }

        @Nullable
        protected static double[] parseOpenLocationCode(Context context, String text)
        {
            try {
                OpenLocationCode.CodeArea area = OpenLocationCode.decode(text);
                return new double[] { area.getCenterLatitude(), area.getCenterLongitude() };

            } catch (IllegalArgumentException e) {
                return null;
            }
        }

        @Nullable
        protected static double[] parseGeoUri(String text)
        {
            String text0 = text;
            if (text.startsWith("geo:")) {
                text0 = text0.replaceFirst("geo:", "");
            }
            return parseCoordinates(text0, ",");
        }
    }

    protected EditTextCoordinatesListener listener = null;
    public void setEditTextCoordinatesListener(EditTextCoordinatesListener listener) {
        this.listener = listener;
    }

    private final static DecimalFormat coordinateFormat = Location.decimalDegreesFormatter();
    public static String formatCoordinate(double value) {
        return coordinateFormat.format(value);
    }

    /**
     * EditTextCoordinatesListener
     */
    public interface EditTextCoordinatesListener
    {
        /**
         * @return true paste event was handled, false unhandled (will fallback to default behavior)
         */
        boolean onPasted(double latitude, double longitude);
        boolean onPasted(double latitude, double longitude, double altitude);

        void onRequestCopy(Context context, Coordinates.CoordinateType type);
    }

    /**
     * SimpleEditTextCoordinatesListener
     */
    public static class SimpleEditTextCoordinatesListener implements EditTextCoordinatesListener
    {
        private final EditTextCoordinates text_locationLat, text_locationLon, text_locationAlt;

        public SimpleEditTextCoordinatesListener(EditTextCoordinates text_latitude, EditTextCoordinates text_longitude, EditTextCoordinates text_altitude)
        {
            text_locationLat = text_latitude;
            text_locationLon = text_longitude;
            text_locationAlt = text_altitude;
        }

        protected String getLatitude() {
            CharSequence latitudeDisplay = text_locationLat.getText();
            return (latitudeDisplay != null ? latitudeDisplay.toString() : null);
        }
        protected String getLongitude() {
            CharSequence longitudeDisplay = text_locationLon.getText();
            return (longitudeDisplay != null ? longitudeDisplay.toString() : null);
        }
        protected String getAltitude() {
            CharSequence altitudeDisplay = text_locationAlt.getText();
            return (altitudeDisplay != null ? altitudeDisplay.toString() : null);
        }

        @Override
        public boolean onPasted(double latitude, double longitude)
        {
            if (text_locationLat != null) {
                text_locationLat.setText(formatCoordinate(latitude));
            }
            if (text_locationLon != null) {
                text_locationLon.setText(formatCoordinate(longitude));
            }
            return true;
        }

        @Override
        public boolean onPasted(double latitude, double longitude, double altitude)
        {
            if (text_locationLat != null) {
                text_locationLat.setText(formatCoordinate(latitude));
            }
            if (text_locationLon != null) {
                text_locationLon.setText(formatCoordinate(longitude));
            }
            if (text_locationAlt != null) {
                text_locationAlt.setText(formatAltitude(altitude));
            }
            return true;
        }

        @Override
        public void onRequestCopy(Context context, Coordinates.CoordinateType type)
        {
            String latitude = getLatitude();
            String longitude = getLongitude();
            ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null && latitude != null && longitude != null)
            {
                String text = null;
                Coordinates c = Coordinates.parseCoordinates(context, latitude + "," + longitude);
                if (c.values != null && c.values.length >= 2)
                {
                    switch (type)
                    {
                        case GEO_URI:
                        case COORDINATE_LIST:
                            text = c.text;
                            break;

                        case FULL_PLUS_CODE:
                            text = OpenLocationCode.encode(c.values[0], c.values[1]);
                            break;
                    }
                }

                if (text != null) {
                    clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.location_label), text));
                    text_locationLat.showToast(context, new Coordinates(text, c.values, type));
                }
            }
        }

        protected String formatAltitude(double value) {
            return String.format(Locale.getDefault(), "%.2f", value);
        }
    }

}
