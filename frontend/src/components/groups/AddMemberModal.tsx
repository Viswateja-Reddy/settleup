import { zodResolver } from '@hookform/resolvers/zod';
import { Loader2, X } from 'lucide-react';
import { useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { z } from 'zod';
import { groupService } from '../../services/groupService';
import type { GroupMemberResponse } from '../../types';
import { getErrorMessage } from '../../utils/format';
import { FormField } from '../common/FormField';

const addMemberSchema = z.object({
  email: z.string().trim().email('Enter a valid email address'),
});

type AddMemberFormValues = z.infer<typeof addMemberSchema>;

interface AddMemberModalProps {
  open: boolean;
  groupId: number;
  groupName: string;
  onClose: () => void;
  onAdded: (member: GroupMemberResponse) => void;
}

export function AddMemberModal({
  open,
  groupId,
  groupName,
  onClose,
  onAdded,
}: AddMemberModalProps) {
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<AddMemberFormValues>({
    resolver: zodResolver(addMemberSchema),
    defaultValues: { email: '' },
  });

  if (!open) return null;

  const onSubmit = async (values: AddMemberFormValues) => {
    try {
      const added = await groupService.addMember(groupId, { email: values.email });
      toast.success(`${added.name} added to ${groupName}`);
      reset();
      onAdded(added);
      onClose();
    } catch (err) {
      toast.error(getErrorMessage(err, 'Failed to add member'));
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4 backdrop-blur-[1px]">
      <div className="w-full max-w-md rounded-xl border border-[#E2E8F0] bg-white p-6 shadow-xl">
        <div className="flex items-center justify-between border-b border-[#E2E8F0] pb-4">
          <div>
            <h3 className="text-base font-semibold text-[#0F172A]">Add member</h3>
            <p className="text-xs text-[#64748B]">Invite a registered SettleUp user to {groupName}.</p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close modal"
            className="rounded-lg p-1.5 text-[#64748B] hover:bg-slate-100 hover:text-[#0F172A]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit(onSubmit)} className="mt-5 space-y-4">
          <FormField
            label="User email"
            htmlFor="member-email"
            error={errors.email?.message}
            hint="The user must already have a SettleUp account."
            required
          >
            <input
              id="member-email"
              type="email"
              placeholder="friend@example.com"
              {...register('email')}
              className="h-10 w-full rounded-lg border border-[#E2E8F0] bg-white px-3 text-sm text-[#0F172A] placeholder:text-[#64748B] focus:border-[#059669] focus:outline-none focus:ring-2 focus:ring-[#059669]/20"
            />
          </FormField>

          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              onClick={onClose}
              disabled={isSubmitting}
              className="rounded-lg border border-[#E2E8F0] bg-white px-4 py-2 text-sm font-medium text-[#0F172A] hover:bg-slate-50 disabled:opacity-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSubmitting}
              className="inline-flex items-center gap-2 rounded-lg bg-[#059669] px-4 py-2 text-sm font-medium text-white hover:bg-[#047857] disabled:opacity-60"
            >
              {isSubmitting && <Loader2 className="h-4 w-4 animate-spin" />}
              Add Member
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
