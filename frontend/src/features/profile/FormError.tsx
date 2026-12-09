import { RotateCw } from "lucide-react";
import { toApiError } from "../../api/errors";
import { Alert } from "../../components/ui/Alert";
import { Button } from "../../components/ui/Button";

/**
 * The form-level error banner. Field errors are shown next to their inputs, so this only
 * explains what is left: a conflict (409), a network error, or a general message.
 */
export function FormError({ error, onReload }: { error: unknown; onReload?: () => void }) {
  if (!error) return null;
  const apiError = toApiError(error);
  if (apiError.status === 409) {
    return (
      <Alert
        tone="warning"
        title="This was changed somewhere else"
        action={
          onReload && (
            <Button size="sm" variant="secondary" icon={<RotateCw className="size-4" />} onClick={onReload}>
              Load latest
            </Button>
          )
        }
      >
        Another tab or device saved newer data. Load the latest version, then make your changes again.
      </Alert>
    );
  }
  return (
    <Alert tone="error" title={apiError.isValidation ? "Please fix the highlighted fields" : "Couldn't save"}>
      {apiError.isValidation ? null : apiError.message}
      {apiError.requestId && !apiError.isValidation && (
        <span className="mt-1 block text-xs opacity-75">Reference: {apiError.requestId}</span>
      )}
    </Alert>
  );
}

