import { useEffect, useState } from 'react';
import { CATEGORIES } from '../services/reportApi';

const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/webp'];
const MAX_BYTES = 5 * 1024 * 1024;

function todayIso() {
  return new Date().toISOString().split('T')[0];
}

export default function ItemReportForm({
  type,
  initialValues,
  submitLabel,
  showImageInput = true,
  onSubmit,
  onCancel,
}) {
  const isFound = type === 'found';
  const locKey = isFound ? 'foundLocation' : 'lostLocation';
  const dateKey = isFound ? 'foundDate' : 'lostDate';

  const [form, setForm] = useState({
    itemName: initialValues?.itemName || '',
    category: initialValues?.category || 'ELECTRONICS',
    description: initialValues?.description || '',
    color: initialValues?.color || '',
    brand: initialValues?.brand || '',
    identificationDetails: initialValues?.identificationDetails || '',
    location: initialValues?.[locKey] || '',
    date: initialValues?.[dateKey] || todayIso(),
  });
  const [imageFile, setImageFile] = useState(null);
  const [previewUrl, setPreviewUrl] = useState('');
  const [errors, setErrors] = useState({});
  const [apiError, setApiError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    return () => {
      if (previewUrl) URL.revokeObjectURL(previewUrl);
    };
  }, [previewUrl]);

  function updateField(field, value) {
    setForm((prev) => ({ ...prev, [field]: value }));
    if (errors[field]) setErrors((prev) => ({ ...prev, [field]: '' }));
  }

  function handleFileChange(e) {
    const file = e.target.files?.[0];
    setErrors((prev) => ({ ...prev, image: '' }));
    if (previewUrl) {
      URL.revokeObjectURL(previewUrl);
      setPreviewUrl('');
    }
    if (!file) {
      setImageFile(null);
      return;
    }
    if (!ALLOWED_TYPES.includes(file.type)) {
      setImageFile(null);
      setErrors((prev) => ({ ...prev, image: 'Only JPEG, PNG, and WebP images are allowed.' }));
      return;
    }
    if (file.size > MAX_BYTES) {
      setImageFile(null);
      setErrors((prev) => ({ ...prev, image: 'Image must not exceed 5 MB.' }));
      return;
    }
    setImageFile(file);
    setPreviewUrl(URL.createObjectURL(file));
  }

  function validate() {
    const next = {};
    if (form.itemName.trim().length < 2) {
      next.itemName = 'Item name must be at least 2 characters.';
    }
    if (!form.category) {
      next.category = 'Category is required.';
    }
    if (form.description.trim().length < 5) {
      next.description = 'Description must be at least 5 characters.';
    }
    if (form.location.trim().length < 2) {
      next[locKey] = 'Location must be at least 2 characters.';
    }
    if (!form.date) {
      next[dateKey] = 'Date is required.';
    } else if (form.date > todayIso()) {
      next[dateKey] = 'Date cannot be in the future.';
    }
    if (errors.image) {
      next.image = errors.image;
    }
    setErrors(next);
    return Object.keys(next).length === 0;
  }

  async function handleSubmit(e) {
    e.preventDefault();
    setApiError('');
    if (!validate()) return;

    const payload = {
      itemName: form.itemName.trim(),
      category: form.category,
      description: form.description.trim(),
      color: form.color.trim() || null,
      brand: form.brand.trim() || null,
      identificationDetails: form.identificationDetails.trim() || null,
      [locKey]: form.location.trim(),
      [dateKey]: form.date,
    };

    setSubmitting(true);
    try {
      await onSubmit(payload, imageFile);
    } catch (err) {
      const data = err.response?.data;
      if (data?.fieldErrors && Object.keys(data.fieldErrors).length > 0) {
        setErrors(data.fieldErrors);
      }
      setApiError(data?.message || 'Unable to save the report. Please try again.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate>
      {apiError && (
        <div className="alert alert-error" role="alert">
          {apiError}
        </div>
      )}

      <div className="form-grid">
        <div className="form-group">
          <label htmlFor="rep-itemName">Item Name *</label>
          <input
            id="rep-itemName"
            type="text"
            value={form.itemName}
            onChange={(e) => updateField('itemName', e.target.value)}
            placeholder="e.g. Black Backpack"
            className={errors.itemName ? 'input-error' : ''}
          />
          {errors.itemName && <span className="field-error">{errors.itemName}</span>}
        </div>

        <div className="form-group">
          <label htmlFor="rep-category">Category *</label>
          <select
            id="rep-category"
            value={form.category}
            onChange={(e) => updateField('category', e.target.value)}
          >
            {CATEGORIES.map((c) => (
              <option key={c} value={c}>
                {c.replace('_', ' ')}
              </option>
            ))}
          </select>
        </div>

        <div className="form-group">
          <label htmlFor="rep-location">{isFound ? 'Found Location *' : 'Lost Location *'}</label>
          <input
            id="rep-location"
            type="text"
            value={form.location}
            onChange={(e) => updateField('location', e.target.value)}
            placeholder="e.g. Central Library, 2nd Floor"
            className={errors[locKey] ? 'input-error' : ''}
          />
          {errors[locKey] && <span className="field-error">{errors[locKey]}</span>}
        </div>

        <div className="form-group">
          <label htmlFor="rep-date">{isFound ? 'Date Found *' : 'Date Lost *'}</label>
          <input
            id="rep-date"
            type="date"
            max={todayIso()}
            value={form.date}
            onChange={(e) => updateField('date', e.target.value)}
            className={errors[dateKey] ? 'input-error' : ''}
          />
          {errors[dateKey] && <span className="field-error">{errors[dateKey]}</span>}
        </div>

        <div className="form-group">
          <label htmlFor="rep-color">Color (optional)</label>
          <input
            id="rep-color"
            type="text"
            value={form.color}
            onChange={(e) => updateField('color', e.target.value)}
            placeholder="e.g. Black"
          />
        </div>

        <div className="form-group">
          <label htmlFor="rep-brand">Brand (optional)</label>
          <input
            id="rep-brand"
            type="text"
            value={form.brand}
            onChange={(e) => updateField('brand', e.target.value)}
            placeholder="e.g. Sony, American Tourister"
          />
        </div>
      </div>

      <div className="form-group">
        <label htmlFor="rep-description">Description *</label>
        <textarea
          id="rep-description"
          rows={3}
          value={form.description}
          onChange={(e) => updateField('description', e.target.value)}
          placeholder="Describe the item clearly..."
          className={errors.description ? 'input-error' : ''}
        />
        {errors.description && <span className="field-error">{errors.description}</span>}
      </div>

      <div className="form-group">
        <label htmlFor="rep-id-details">Identification Details (optional)</label>
        <input
          id="rep-id-details"
          type="text"
          value={form.identificationDetails}
          onChange={(e) => updateField('identificationDetails', e.target.value)}
          placeholder="Distinctive marks, stickers, keychain, etc."
        />
      </div>

      {showImageInput && (
        <div className="form-group">
          <label htmlFor="rep-image">Item Image (optional · JPEG, PNG, WebP · max 5 MB)</label>
          <input
            id="rep-image"
            type="file"
            accept="image/jpeg,image/png,image/webp"
            onChange={handleFileChange}
          />
          {errors.image && <span className="field-error">{errors.image}</span>}
          {previewUrl && (
            <div className="image-preview">
              <img src={previewUrl} alt="Selected preview" />
            </div>
          )}
        </div>
      )}

      <div className="form-actions">
        <button type="submit" className="btn btn-primary" disabled={submitting}>
          {submitting ? 'Saving…' : submitLabel}
        </button>
        {onCancel && (
          <button type="button" className="btn btn-outline" onClick={onCancel} disabled={submitting}>
            Cancel
          </button>
        )}
      </div>
    </form>
  );
}
